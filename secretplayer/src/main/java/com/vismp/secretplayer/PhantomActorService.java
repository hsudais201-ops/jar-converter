package com.vismp.secretplayer;

import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.Sound;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class PhantomActorService {
    private static final double LOOK_CONE_DEGREES=30.0;
    private static final int RETREAT_UPDATES=3;
    private static final double MIN_STALK_DISTANCE=2.1;
    private static final double MAX_STALK_DISTANCE=3.6;
    private final JavaPlugin plugin;
    private final Map<String,ArmorStand> actors=new HashMap<>();
    private final Map<String,BukkitTask> tasks=new HashMap<>();
    private final Map<String,BukkitTask> sceneTasks=new HashMap<>();
    private final Map<String,Integer> watchedRetreats=new HashMap<>();
    private final StalkTargetRegistry stalkTargets=new StalkTargetRegistry();
    private final PhantomTargetRegistry activeTargets=new PhantomTargetRegistry();

    public PhantomActorService(JavaPlugin plugin){this.plugin=plugin;}

    public boolean follow(String phantom,Player target,boolean stalking){
        stopTask(phantom);
        Location initial=target.getLocation().clone();
        initial.add(stalking?target.getLocation().getDirection().clone().multiply(-2.8):new Vector(1.5,0,0));
        ArmorStand actor=ensureActor(phantom,initial);
        actor.teleport(initial);
        activeTargets.track(phantom,target.getUniqueId());
        if(stalking) stalkTargets.track(phantom,target.getUniqueId());
        BukkitTask task=Bukkit.getScheduler().runTaskTimer(plugin,()->{
            String actorKey=key(phantom);
            if(!target.isOnline()||!actor.isValid()){stopTask(phantom);return;}
            Location targetLocation=target.getLocation();
            if(actor.getWorld()!=target.getWorld()){
                watchedRetreats.remove(actorKey);
                setActorVisible(actor,true);
                Location moved=targetLocation.clone().add(stalking?targetLocation.getDirection().clone().multiply(-2.8):new Vector(1.5,0,0));
                if(safeMovementSpot(moved))actor.teleport(moved);else stopTask(phantom);return;
            }
            if(stalking){
                boolean watched=isTargetWatching(target,actor);
                setActorVisible(actor,PhantomAwareness.shouldBeVisible(watched));
                if(watched){retreatWhileWatched(actorKey,actor,targetLocation);return;}
                watchedRetreats.remove(actorKey);
                Location actorLocation=actor.getLocation();
                double distanceSquared=actorLocation.distanceSquared(targetLocation);
                double distance=Math.sqrt(distanceSquared);
                if(!PhantomMovement.needsStalkCorrection(distance,MIN_STALK_DISTANCE,MAX_STALK_DISTANCE))return;
                if(distance<MIN_STALK_DISTANCE){
                    Vector away=actorLocation.toVector().subtract(targetLocation.toVector()).setY(0);
                    if(away.lengthSquared()<1.0E-6)away=targetLocation.getDirection().setY(0).multiply(-1);
                    if(away.lengthSquared()<1.0E-6)away=new Vector(0,0,1);
                    moveToward(actor,actorLocation.clone().add(away.normalize().multiply(2.0)),0.55);
                }else{
                    Vector direction=targetLocation.getDirection().setY(0).normalize();
                    if(direction.lengthSquared()<0.01)direction=new Vector(0,0,1);
                    Location behind=targetLocation.clone().subtract(direction.multiply(2.8));
                    behind.setY(targetLocation.getY());
                    moveToward(actor,behind,0.55);
                }
            }else{
                Location followPoint=targetLocation.clone().add(1.5,0,0);
                if(actor.getLocation().distanceSquared(followPoint)>2.25)moveToward(actor,followPoint,0.65);
            }
        },1L,10L);
        tasks.put(key(phantom),task);return true;
    }

    private static boolean isTargetWatching(Player target,ArmorStand actor){
        Location eye=target.getEyeLocation(), point=actor.getLocation().clone().add(0,0.9,0);
        Vector look=eye.getDirection();
        return PhantomAwareness.isLookingAt(look.getX(),look.getY(),look.getZ(),
            eye.getX(),eye.getY(),eye.getZ(),point.getX(),point.getY(),point.getZ(),
            target.hasLineOfSight(actor),LOOK_CONE_DEGREES);
    }

    private void retreatWhileWatched(String actorKey,ArmorStand actor,Location targetLocation){
        int remaining=watchedRetreats.computeIfAbsent(actorKey,k->RETREAT_UPDATES);
        if(remaining<=0)return;
        Vector away=actor.getLocation().toVector().subtract(targetLocation.toVector()).setY(0);
        if(away.lengthSquared()<1.0E-6)away=targetLocation.getDirection().setY(0).multiply(-1);
        if(away.lengthSquared()<1.0E-6)away=new Vector(0,0,1);
        Location retreat=actor.getLocation().clone().add(away.normalize().multiply(2.0));
        boolean moved=moveToward(actor,retreat,0.55);
        watchedRetreats.put(actorKey,PhantomAwareness.remainingRetreats(remaining,moved));
    }

    /** Briefly steps sideways from cover only when the destination is safe and exposes a clear view. */
    public boolean peek(String phantom,Player target){
        stopTask(phantom);
        if(target==null||!target.isOnline())return false;
        ArmorStand existing=actors.get(key(phantom));
        Location spawn=target.getLocation().clone().subtract(target.getLocation().getDirection().clone().multiply(3.0));
        Location origin=(existing==null||!existing.isValid())?spawn:existing.getLocation().clone();
        if(origin.getWorld()!=target.getWorld()||clearView(origin,target.getEyeLocation()))return false;
        PhantomPeek.Offset[] offsets=PhantomPeek.sideOffsets(origin.getX(),origin.getZ(),
                target.getLocation().getX(),target.getLocation().getZ(),1.0);
        Location chosen=null;
        for(PhantomPeek.Offset offset:offsets){
            Location candidate=origin.clone().add(offset.x(),0,offset.z());
            if(!safePeekSpot(candidate)||pathBlocked(origin,candidate)||!clearView(candidate,target.getEyeLocation()))continue;
            chosen=candidate;break;
        }
        if(chosen==null)return false;
        final ArmorStand actor=(existing==null||!existing.isValid())?ensureActor(phantom,origin):existing;
        if(!actor.teleport(chosen))return false;
        face(actor,target.getLocation());
        BukkitTask task=Bukkit.getScheduler().runTaskLater(plugin,()->{
            if(actor.isValid()&&actor.getWorld()==origin.getWorld()&&safePeekSpot(origin))actor.teleport(origin);
        },30L);
        tasks.put(key(phantom),task);
        return true;
    }

    private static boolean safePeekSpot(Location location){
        if(location.getWorld()==null)return false;
        org.bukkit.block.Block feet=location.getBlock();
        org.bukkit.block.Block head=feet.getRelative(0,1,0);
        org.bukkit.block.Block floor=feet.getRelative(0,-1,0);
        return feet.isPassable()&&head.isPassable()&&floor.getType().isSolid();
    }

    private static boolean clearView(Location from,Location to){
        Location eye=from.clone().add(0,1.4,0);
        Vector delta=to.toVector().subtract(eye.toVector());
        double distance=delta.length();
        if(distance<1.0E-6)return true;
        RayTraceResult hit=from.getWorld().rayTraceBlocks(eye,delta.multiply(1.0/distance),
                distance,FluidCollisionMode.NEVER,true);
        return hit==null||hit.getHitBlock()==null;
    }

    public boolean stare(String phantom,Player target){
        stopTask(phantom);
        Location spawn=target.getLocation().clone().subtract(target.getLocation().getDirection().clone().multiply(4.0));
        ArmorStand actor=ensureActor(phantom,spawn);actor.teleport(spawn);face(actor,target.getLocation());
        activeTargets.track(phantom,target.getUniqueId());
        BukkitTask task=Bukkit.getScheduler().runTaskTimer(plugin,()->{
            if(!target.isOnline()||!actor.isValid()||actor.getWorld()!=target.getWorld()){stopTask(phantom);return;}
            face(actor,target.getLocation());
        },1L,5L);
        tasks.put(key(phantom),task);return true;
    }
    /** Runs a validated built-in scene. Scene actions never modify world blocks. */
    public boolean playScene(String phantom, Player target, PhantomScene scene) {
        if (target == null || !target.isOnline() || scene == null || !plugin.isEnabled()) return false;
        stopTask(phantom);
        activeTargets.track(phantom, target.getUniqueId());
        runSceneStep(phantom, target, scene, 0);
        return true;
    }

    private void runSceneStep(String phantom, Player target, PhantomScene scene, int index) {
        if (index >= scene.steps().size()) {
            activeTargets.clear(phantom);
            sceneTasks.remove(key(phantom));
            return;
        }
        PhantomScene.Step step = scene.steps().get(index);
        BukkitTask task = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            sceneTasks.remove(key(phantom));
            if (!target.isOnline() || !plugin.isEnabled() || !activeTargets.matching(target.getUniqueId()).contains(key(phantom))) {
                stopTask(phantom);
                return;
            }
            switch (step.action()) {
                case APPROACH_TARGET -> {
                    Location destination = target.getLocation().clone()
                            .subtract(target.getLocation().getDirection().clone().setY(0).normalize().multiply(2.5));
                    if (!safeMovementSpot(destination)) {
                        stopTask(phantom);
                        return;
                    }
                    ArmorStand actor = ensureActor(phantom, destination);
                    actor.teleport(destination);
                    setActorVisible(actor, true);
                    face(actor, target.getLocation());
                }
                case KNOCK -> {
                    target.playSound(target.getLocation(), Sound.BLOCK_WOODEN_DOOR_CLOSE, 0.8f, 0.75f);
                    ArmorStand actor = actors.get(key(phantom));
                    if (actor != null && actor.isValid()) face(actor, target.getLocation());
                }
                case WAIT -> { /* Deliberate silence. */ }
                case LEAVE_SIGN -> {
                    ArmorStand actor = actors.get(key(phantom));
                    if (actor != null && actor.isValid()) {
                        actor.setCustomName("§7" + step.text());
                        actor.setCustomNameVisible(true);
                    }
                }
                case VANISH -> {
                    ArmorStand actor = actors.remove(key(phantom));
                    if (actor != null && actor.isValid()) actor.remove();
                    activeTargets.clear(phantom);
                }
            }
            if (index + 1 < scene.steps().size()) runSceneStep(phantom, target, scene, index + 1);
            else {
                activeTargets.clear(phantom);
                sceneTasks.remove(key(phantom));
            }
        }, step.delayTicks());
        sceneTasks.put(key(phantom), task);
    }

    public int calm(Player target){Set<String> stalkers=stalkTargets.matching(target.getUniqueId());for(String p:stalkers)stopTask(p);return stalkers.size();}

    /** Stops every persistent behaviour assigned to a player who died or disconnected. */
    public int stopTarget(java.util.UUID targetId){
        Set<String> assigned=activeTargets.matching(targetId);
        for(String phantom:assigned)stopTask(phantom);
        return assigned.size();
    }
    public boolean goTo(String phantom,World world,double x,double y,double z){
        Location dest=new Location(world,x,y,z);
        if(y<world.getMinHeight()||y>=world.getMaxHeight()||!world.getWorldBorder().isInside(dest))return false;
        if(!dest.getChunk().isLoaded())dest.getChunk().load();
        stopTask(phantom);ensureActor(phantom,dest).teleport(dest);return true;
    }
    public boolean hold(String phantom,Material material,Location spawnAt){
        if(material==null||!material.isItem())return false;
        stopTask(phantom);ArmorStand actor=ensureActor(phantom,spawnAt);actor.teleport(spawnAt);
        actor.getEquipment().setItemInMainHand(new ItemStack(material));return true;
    }
    public void stop(String phantom){stopTask(phantom);}
    public void remove(String phantom){stopTask(phantom);ArmorStand a=actors.remove(key(phantom));if(a!=null&&a.isValid())a.remove();}
    public void removeAll(){for(String n:Set.copyOf(actors.keySet()))remove(n);}
    public void shutdown(){
        for(BukkitTask t:tasks.values())t.cancel();tasks.clear();
        for(BukkitTask t:sceneTasks.values())t.cancel();sceneTasks.clear();watchedRetreats.clear();stalkTargets.clearAll();activeTargets.clearAll();
        for(ArmorStand a:actors.values())if(a.isValid())a.remove();actors.clear();
    }
    private boolean moveToward(ArmorStand actor,Location destination,double maxStep){
        Location current=actor.getLocation();
        if(current.getWorld()!=destination.getWorld())return safeMovementSpot(destination)&&actor.teleport(destination);
        PhantomMovement.Step step=PhantomMovement.step(current.getX(),current.getY(),current.getZ(),
            destination.getX(),destination.getY(),destination.getZ(),maxStep);
        Location next=current.clone();next.setX(step.x());next.setY(step.y());next.setZ(step.z());
        double dx=next.getX()-current.getX(), dz=next.getZ()-current.getZ();
        if(Math.hypot(dx,dz)>1.0E-6)next.setYaw(PhantomMovement.smoothYaw(current.getYaw(),PhantomMovement.yawToward(dx,dz),28.0f));
        return safeMovementSpot(next)&&!pathBlocked(current,next)&&actor.teleport(next);
    }
    private static boolean safeMovementSpot(Location location){
        if(location.getWorld()==null)return false;
        World world=location.getWorld();
        if(location.getY()<world.getMinHeight()||location.getY()>=world.getMaxHeight()-1
                ||!world.getWorldBorder().isInside(location)||!location.getChunk().isLoaded())return false;
        org.bukkit.block.Block feet=location.getBlock();
        org.bukkit.block.Block head=feet.getRelative(0,1,0);
        org.bukkit.block.Block floor=feet.getRelative(0,-1,0);
        Material floorType=floor.getType();
        return feet.isPassable()&&head.isPassable()&&!feet.isLiquid()&&!head.isLiquid()
                &&floorType.isSolid()&&!floor.isLiquid()&&!isHazard(floorType)
                &&!isHazard(feet.getType())&&!isHazard(head.getType());
    }

    private static boolean isHazard(Material material){
        return switch(material){
            case LAVA,FIRE,SOUL_FIRE,MAGMA_BLOCK,CAMPFIRE,SOUL_CAMPFIRE,CACTUS,
                    SWEET_BERRY_BUSH,POWDER_SNOW -> true;
            default -> false;
        };
    }

    private static boolean pathBlocked(Location from,Location to){
        Vector delta=to.toVector().subtract(from.toVector());double distance=delta.length();
        if(distance<1.0E-6)return false;
        Vector direction=delta.multiply(1.0/distance);World world=from.getWorld();
        for(double height:new double[]{0.45,1.45}){
            RayTraceResult hit=world.rayTraceBlocks(from.clone().add(0,height,0),direction,distance,FluidCollisionMode.ALWAYS,true);
            if(hit!=null&&hit.getHitBlock()!=null)return true;
        }
        return false;
    }
    private static void face(ArmorStand actor,Location target){
        Location o=actor.getLocation();
        float targetYaw=PhantomLook.yaw(o.getX(),o.getZ(),target.getX(),target.getZ());
        float targetPitch=PhantomLook.pitch(o.getX(),o.getY()+1.4,o.getZ(),target.getX(),target.getY()+1.0,target.getZ());
        actor.setRotation(PhantomMovement.smoothYaw(o.getYaw(),targetYaw,24.0f),
                PhantomMovement.smoothPitch(o.getPitch(),targetPitch,16.0f));
    }
    private ArmorStand ensureActor(String phantom,Location location){
        String k=key(phantom);ArmorStand existing=actors.get(k);if(existing!=null&&existing.isValid())return existing;
        ArmorStand stand=(ArmorStand)location.getWorld().spawnEntity(location,EntityType.ARMOR_STAND);
        stand.setCustomName("§7"+phantom);stand.setCustomNameVisible(true);stand.setInvulnerable(true);
        stand.setPersistent(false);stand.setSilent(true);stand.setCanPickupItems(false);stand.setCollidable(false);
        stand.setArms(true);stand.setBasePlate(false);actors.put(k,stand);return stand;
    }
    private static void setActorVisible(ArmorStand actor,boolean visible){
        actor.setVisible(visible);
        actor.setCustomNameVisible(visible);
    }
    private void stopTask(String phantom){
        String k=key(phantom);BukkitTask task=tasks.remove(k);if(task!=null)task.cancel();
        BukkitTask sceneTask=sceneTasks.remove(k);if(sceneTask!=null)sceneTask.cancel();
        watchedRetreats.remove(k);stalkTargets.clear(k);activeTargets.clear(k);
        ArmorStand actor=actors.get(k);
        if(actor!=null&&actor.isValid())setActorVisible(actor,PhantomAwareness.shouldBeVisible(false));
    }
    private static String key(String value){return value.toLowerCase(Locale.ROOT);}
}
