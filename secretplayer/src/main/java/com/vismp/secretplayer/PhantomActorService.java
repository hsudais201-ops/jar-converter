package com.vismp.secretplayer;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.NamespacedKey;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Sign;
import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.type.Door;
import org.bukkit.block.TileState;
import org.bukkit.block.sign.Side;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.Sound;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import java.util.HashMap;
import java.util.Locale;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class PhantomActorService {
    private static final double LOOK_CONE_DEGREES=30.0;
    private static final int RETREAT_UPDATES=3;
    private static final double MIN_STALK_DISTANCE=2.1;
    private static final double MAX_STALK_DISTANCE=3.6;
    private final JavaPlugin plugin;
    private final Map<String,ArmorStand> actors=new HashMap<>();
    // Paper entity visibility is viewer-scoped; only the intended encounter target receives this proxy.
    private final Map<java.util.UUID, java.util.UUID> actorViewers = new HashMap<>();
    private final Map<java.util.UUID, BukkitTask> clientPlayerSyncTasks = new HashMap<>();
    private final Set<java.util.UUID> activeClientPlayers = new java.util.HashSet<>();
    private final Map<java.util.UUID, java.util.UUID> clientPlayerViewers = new HashMap<>();
    private final Map<String,BukkitTask> tasks=new HashMap<>();
    private final Map<String,BukkitTask> sceneTasks=new HashMap<>();
    private final Map<String,BukkitTask> idleAnimations=new HashMap<>();
    private final Map<String,Integer> watchedRetreats=new HashMap<>();
    private final Map<String,Integer> lookAwayUpdates=new HashMap<>();
    private final Map<String,Location> previousTargetLocations=new HashMap<>();
    private final Map<String,Location> lastSeenActorLocations=new HashMap<>();
    private final Map<String,Integer> orbitSides=new HashMap<>();
    private final Map<String,Integer> stalkPauseUpdates=new HashMap<>();
    private final Map<String,Integer> distantWatchUpdates=new HashMap<>();
    private final Map<String,Integer> encounterAbandonUpdates=new HashMap<>();
    private final Map<String,Integer> discoveryCounts=new HashMap<>();
    private final Map<String,Integer> stalkUpdateSamples=new HashMap<>();
    private final Map<String,java.util.LinkedHashSet<String>> compromisedCoverPositions=new HashMap<>();
    private final Map<String,Double> orbitAngleOffsets=new HashMap<>();
    private final Map<String,java.util.LinkedHashSet<Integer>> recentSearchDirections=new HashMap<>();
    private final Map<String,Integer> lastSearchSector=new HashMap<>();
    private final Map<String,PhantomCoordinationPolicy.Assignment> coordinationAssignments=new HashMap<>();
    private record FocusedEncounter(String phantomKey,long expiresAtNanos) { }
    private final Map<java.util.UUID,FocusedEncounter> focusedEncounters=new HashMap<>();
    private final Map<java.util.UUID,Map<Integer,Long>> sharedEncounterMemory=new HashMap<>();
    private final Map<String,Integer> sceneRanks=new HashMap<>();
    private final Map<String,Long> stalkPauseSeeds=new HashMap<>();
    private final Map<String,java.util.LinkedHashSet<String>> recentPeekPositions=new HashMap<>();
    private final Map<String,Location> coverDestinations=new HashMap<>();
    private final Map<String,java.util.LinkedHashSet<String>> recentCoverPositions=new HashMap<>();
    private final Map<String,Location> sceneSigns=new HashMap<>();
    private final Map<String,BukkitTask> sceneSignTasks=new HashMap<>();
    private final NamespacedKey sceneSignKey;
    private final StalkTargetRegistry stalkTargets=new StalkTargetRegistry();
    private final PhantomTargetRegistry sceneTargets=new PhantomTargetRegistry();
    private final PhantomTargetRegistry activeTargets=new PhantomTargetRegistry();

    public PhantomActorService(JavaPlugin plugin){this.plugin=plugin;this.sceneSignKey=new NamespacedKey(plugin,"temporary-scene-sign");}

    public boolean follow(String phantom,Player target,boolean stalking){
        stopTask(phantom);
        activeTargets.track(phantom,target.getUniqueId());
        if(stalking)stalkTargets.track(phantom,target.getUniqueId());
        Set<String> peers=stalking?stalkTargets.matching(target.getUniqueId())
                :activeTargets.matching(target.getUniqueId());
        for(String peer:peers){
            if(stalking)coordinationAssignments.put(peer,
                    PhantomCoordinationPolicy.assign(peers,peer));
        }
        PhantomCoordinationPolicy.Assignment coordination=coordinationAssignments.getOrDefault(
                key(phantom),PhantomCoordinationPolicy.single());
        Location initial=target.getLocation().clone();
        Vector initialDirection=stalking?target.getLocation().getDirection().clone().multiply(-2.8):new Vector(1.5,0,0);
        if(stalking){
            Vector lateral=new Vector(-initialDirection.getZ(),0,initialDirection.getX());
            if(lateral.lengthSquared()>1.0E-6)initialDirection.add(lateral.normalize().multiply(coordination.lateralOffset()));
        }
        initial.add(initialDirection);
        Location safeInitial = safeSpawnNear(target, initial);
        if (safeInitial == null) {
            stopTask(phantom);
            return false;
        }
        ArmorStand actor = ensureActor(phantom, safeInitial);
        bindActorViewer(actor, target);
        if (!actor.teleport(safeInitial)) {
            remove(phantom);
            return false;
        }
        if(stalking) {
            String stalkKey=key(phantom);
            stalkPauseSeeds.put(stalkKey,target.getUniqueId().getMostSignificantBits()
                    ^ target.getUniqueId().getLeastSignificantBits() ^ System.nanoTime() ^ phantom.hashCode());
            stalkUpdateSamples.put(stalkKey,0);
        }
        BukkitTask task=Bukkit.getScheduler().runTaskTimer(plugin,()->{
            String actorKey=key(phantom);
            if(TargetLifecyclePolicy.shouldRemoveProxy(target.isOnline(),actor.isValid())){remove(phantom);return;}
            Location targetLocation=target.getLocation();
            Location previousTargetLocation=previousTargetLocations.put(actorKey, targetLocation.clone());
            if(stalking)recordPlayerSearchDirection(actorKey,targetLocation.getDirection());
            if(actor.getWorld()!=target.getWorld()){
                focusedEncounters.remove(target.getUniqueId());
                sharedEncounterMemory.remove(target.getUniqueId());
                watchedRetreats.remove(actorKey);
                lookAwayUpdates.remove(actorKey);
                previousTargetLocations.remove(actorKey);
                lastSeenActorLocations.remove(actorKey);
                stalkPauseUpdates.remove(actorKey);
                distantWatchUpdates.remove(actorKey);
                encounterAbandonUpdates.remove(actorKey);
                discoveryCounts.remove(actorKey);
                compromisedCoverPositions.remove(actorKey);
                orbitAngleOffsets.remove(actorKey);
                recentSearchDirections.remove(actorKey);
                lastSearchSector.remove(actorKey);
                stalkUpdateSamples.put(actorKey,0);
                coverDestinations.remove(actorKey);
                setActorVisible(actor,true);
                Location moved=targetLocation.clone().add(stalking?targetLocation.getDirection().clone().multiply(-2.8):new Vector(1.5,0,0));
                if(!safeMovementSpot(moved)||!actor.teleport(moved)){remove(phantom);return;}
            }
            if(stalking){
                boolean watched=isTargetWatching(target,actor);
                int abandoning=encounterAbandonUpdates.getOrDefault(actorKey,0);
                if(abandoning>0){
                    setActorVisible(actor,false);
                    if(!watched){
                        abandoning--;
                        if(abandoning<=0){
                            if(relocateAfterAbandonment(actorKey,actor,target)){
                                encounterAbandonUpdates.remove(actorKey);
                                lookAwayUpdates.put(actorKey,boundedConfig("phantom.look-away-reveal-updates",2,1,6));
                            }else encounterAbandonUpdates.put(actorKey,1);
                        }else encounterAbandonUpdates.put(actorKey,abandoning);
                    }
                    return;
                }
                int revealUpdates = boundedConfig("phantom.look-away-reveal-updates", 2, 1, 6);
                int lookAway = watched ? 0 : Math.min(revealUpdates,
                        lookAwayUpdates.getOrDefault(actorKey, revealUpdates) + 1);
                lookAwayUpdates.put(actorKey, lookAway);
                setActorVisible(actor, PhantomBehaviourPolicy.shouldBeVisible(watched, lookAway, revealUpdates));
                if(watched){
                    focusedEncounters.put(target.getUniqueId(),new FocusedEncounter(actorKey,
                            System.nanoTime()+2_500_000_000L));
                    if(!lastSeenActorLocations.containsKey(actorKey)){
                        lastSeenActorLocations.put(actorKey,actor.getLocation().clone());
                        Vector exposedVector=actor.getLocation().toVector().subtract(targetLocation.toVector()).setY(0);
                        if(exposedVector.lengthSquared()>1.0E-6){
                            Map<Integer,Long> shared=sharedEncounterMemory.computeIfAbsent(target.getUniqueId(),id->new java.util.LinkedHashMap<>());
                            SharedEncounterMemoryPolicy.remember(shared,
                                    EncounterMemoryPolicy.directionSector(exposedVector.getX(),exposedVector.getZ()),
                                    System.nanoTime(),45_000_000_000L,8);
                        }
                        rememberCompromisedCover(actorKey,actor.getLocation());
                        Location previousCover=coverDestinations.get(actorKey);
                        if(previousCover!=null)rememberCompromisedCover(actorKey,previousCover);
                        int discoveries=discoveryCounts.getOrDefault(actorKey,0)+1;
                        discoveryCounts.put(actorKey,discoveries);
                        int previousSide=orbitSides.getOrDefault(actorKey,(key(phantom).hashCode()&1)==0?1:-1);
                        int nextSide=-previousSide;
                        orbitSides.put(actorKey,nextSide);
                        Location sighting=lastSeenActorLocations.get(actorKey);
                        double baseBearing=Math.toDegrees(Math.atan2(sighting.getZ()-targetLocation.getZ(),
                                sighting.getX()-targetLocation.getX()));
                        orbitAngleOffsets.put(actorKey,EncounterMemoryPolicy.chooseApproachOffset(
                                baseBearing,nextSide,recentSearchDirections.get(actorKey),
                                stalkPauseSeeds.getOrDefault(actorKey,0L),discoveries));
                        int threshold=boundedConfig("phantom.abandon-after-discoveries",3,2,8);
                        if(plugin.getConfig().getBoolean("phantom.encounter-abandonment-enabled",true)
                                &&EncounterResetPolicy.shouldAbandon(discoveries,threshold)){
                            long seed=stalkPauseSeeds.getOrDefault(actorKey,0L);
                            int minSeconds=boundedConfig("phantom.abandon-min-seconds",8,3,60);
                            int maxSeconds=boundedConfig("phantom.abandon-max-seconds",16,minSeconds,120);
                            int delay=EncounterResetPolicy.abandonmentUpdates(seed,discoveries,
                                    minSeconds,maxSeconds);
                            encounterAbandonUpdates.put(actorKey,delay);
                            discoveryCounts.put(actorKey,0);
                            lastSeenActorLocations.remove(actorKey);
                            coverDestinations.remove(actorKey);
                            setActorVisible(actor,false);
                            return;
                        }
                    }
                    if(!seekCover(actorKey,actor,target))retreatWhileWatched(actorKey,actor,targetLocation);
                    return;
                }
                Location actorNow=actor.getLocation();
                double moveX=previousTargetLocation==null?0.0:targetLocation.getX()-previousTargetLocation.getX();
                double moveZ=previousTargetLocation==null?0.0:targetLocation.getZ()-previousTargetLocation.getZ();
                Vector fromTargetToActor=actorNow.toVector().subtract(targetLocation.toVector()).setY(0);
                PhantomCoordinationPolicy.Assignment groupRole=coordinationAssignments.getOrDefault(
                        actorKey,PhantomCoordinationPolicy.single());
                PhantomGroupResponsePolicy.Response groupResponse=PhantomGroupResponsePolicy.choose(
                        moveX,moveZ,fromTargetToActor.getX(),fromTargetToActor.getZ(),
                        groupRole.rank(),groupRole.count());
                if(groupResponse==PhantomGroupResponsePolicy.Response.RETREAT){
                    Vector away=fromTargetToActor;
                    if(away.lengthSquared()>1.0E-6){
                        moveToward(actor,actorNow.clone().add(away.normalize().multiply(2.0)),0.55);
                        return;
                    }
                }else if(groupResponse==PhantomGroupResponsePolicy.Response.HOLD){
                    face(actor,targetLocation);
                    return;
                }else if(groupResponse==PhantomGroupResponsePolicy.Response.DISPERSE_LEFT
                        ||groupResponse==PhantomGroupResponsePolicy.Response.DISPERSE_RIGHT){
                    Vector away=fromTargetToActor;
                    if(away.lengthSquared()>1.0E-6){
                        away.normalize();
                        Vector side=new Vector(-away.getZ(),0,away.getX());
                        double sign=groupResponse==PhantomGroupResponsePolicy.Response.DISPERSE_LEFT?-1.0:1.0;
                        Location disperse=actorNow.clone().add(side.multiply(sign*2.0));
                        if(moveToward(actor,disperse,0.45))return;
                    }
                    face(actor,targetLocation);
                    return;
                }
                FocusedEncounter focus=activeFocus(target.getUniqueId());
                if(focus!=null&&!focus.phantomKey().equals(actorKey)){
                    ArmorStand distraction=actors.get(focus.phantomKey());
                    PhantomCoordinationPolicy.Assignment role=coordinationAssignments.getOrDefault(
                            actorKey,PhantomCoordinationPolicy.single());
                    PhantomCoordinationPolicy.Assignment focusRole=coordinationAssignments.getOrDefault(
                            focus.phantomKey(),PhantomCoordinationPolicy.single());
                    if(distraction!=null&&distraction.isValid()&&role.count()>1){
                        Map<Integer,Long> shared=sharedEncounterMemory.computeIfAbsent(
                                target.getUniqueId(),id->new java.util.LinkedHashMap<>());
                        int approachSector=SharedEncounterMemoryPolicy.chooseSector(shared,System.nanoTime(),
                                45_000_000_000L,actorKey.hashCode(),role.rank());
                        double angle=Math.toRadians(approachSector*45.0);
                        Vector lateral=new Vector(Math.cos(angle),0,Math.sin(angle));
                        double radius=PhantomDeceptionPolicy.flankDistance(role.rank(),focusRole.rank());
                        Location flank=targetLocation.clone().add(lateral.multiply(radius));
                        flank.setY(targetLocation.getY());
                        setActorVisible(actor,true);
                        if(actor.getLocation().distanceSquared(flank)>0.20){
                            moveToward(actor,flank,0.45);
                        }else face(actor,targetLocation);
                        return;
                    }
                }
                if(tryOrbitAfterDiscovery(actorKey,actor,target))return;
                watchedRetreats.remove(actorKey);
                Location actorLocation=actor.getLocation();
                double distanceSquared=actorLocation.distanceSquared(targetLocation);
                double distance=Math.sqrt(distanceSquared);
                double targetMovement=previousTargetLocation==null?0.0:
                        Math.hypot(targetLocation.getX()-previousTargetLocation.getX(),
                                targetLocation.getZ()-previousTargetLocation.getZ());
                boolean targetMoving=targetMovement>=0.12;
                boolean recentlyDiscovered=lastSeenActorLocations.containsKey(actorKey);
                StalkPersonalityPolicy.Profile personality=StalkPersonalityPolicy.profile(phantom.hashCode());
                double preferredDistance=StalkPersonalityPolicy.preferredDistance(
                        PhantomBehaviourPolicy.preferredStalkDistance(targetMoving,recentlyDiscovered),personality);
                if(plugin.getConfig().getBoolean("phantom.distant-watch-enabled",true)
                        &&distance>=4.0&&distance<=8.0){
                    int remainingWatch=distantWatchUpdates.getOrDefault(actorKey,0);
                    if(remainingWatch>0){distantWatchUpdates.put(actorKey,remainingWatch-1);face(actor,targetLocation);return;}
                    int sample=stalkUpdateSamples.getOrDefault(actorKey,0)+1;
                    stalkUpdateSamples.put(actorKey,sample);
                    int watch=StalkPersonalityPolicy.distantWatchDuration(
                            stalkPauseSeeds.getOrDefault(actorKey,0L),sample,personality);
                    if(watch>0){distantWatchUpdates.put(actorKey,watch);face(actor,targetLocation);return;}
                }else distantWatchUpdates.remove(actorKey);
                double proactiveDistance = boundedConfig("phantom.proactive-retreat-distance-blocks", 6, 4, 10);
                Location hidingArea=coverDestinations.getOrDefault(actorKey,actorLocation);
                double targetToHideX=hidingArea.getX()-targetLocation.getX();
                double targetToHideZ=hidingArea.getZ()-targetLocation.getZ();
                boolean approachingHide=previousTargetLocation!=null
                        &&StalkEncounterPolicy.targetApproachingArea(
                                targetLocation.getX()-previousTargetLocation.getX(),
                                targetLocation.getZ()-previousTargetLocation.getZ(),
                                targetToHideX,targetToHideZ,0.12,0.55,
                                Math.max(proactiveDistance,10.0));
                if(approachingHide) {
                    coverDestinations.remove(actorKey);
                    Vector away = actorLocation.toVector().subtract(targetLocation.toVector()).setY(0);
                    if (away.lengthSquared() > 1.0E-6) {
                        moveToward(actor, actorLocation.clone().add(away.normalize().multiply(2.0)), 0.55);
                        return;
                    }
                }
                coverDestinations.remove(actorKey);
                if(!PhantomMovement.needsStalkCorrection(distance,
                        Math.max(MIN_STALK_DISTANCE,preferredDistance-0.35),
                        Math.min(MAX_STALK_DISTANCE,preferredDistance+0.35))) {
                    int remainingPause=stalkPauseUpdates.getOrDefault(actorKey,0);
                    if(remainingPause>0){
                        stalkPauseUpdates.put(actorKey,remainingPause-1);
                        return;
                    }
                    int sample=stalkUpdateSamples.getOrDefault(actorKey,0)+1;
                    stalkUpdateSamples.put(actorKey,sample);
                    int pause=StalkEncounterPolicy.pauseDuration(
                            stalkPauseSeeds.getOrDefault(actorKey,0L),sample,targetMoving,
                            Math.max(0,Math.min(40,boundedConfig("phantom.stalk-pause-chance-percent",14,0,40)+personality.pauseChanceBonus())),
                            Math.max(0,Math.min(25,boundedConfig("phantom.moving-pause-chance-percent",5,0,25)+personality.pauseChanceBonus()/2)),
                            boundedConfig("phantom.max-stalk-pause-updates",3,1,6));
                    if(pause>0){
                        stalkPauseUpdates.put(actorKey,pause);
                        return;
                    }
                    return;
                }
                stalkPauseUpdates.remove(actorKey);
                if(distance<MIN_STALK_DISTANCE){
                    Vector away=actorLocation.toVector().subtract(targetLocation.toVector()).setY(0);
                    if(away.lengthSquared()<1.0E-6)away=targetLocation.getDirection().setY(0).multiply(-1);
                    if(away.lengthSquared()<1.0E-6)away=new Vector(0,0,1);
                    moveToward(actor,actorLocation.clone().add(away.normalize().multiply(2.0)),0.55);
                }else{
                    Vector direction=targetLocation.getDirection().setY(0).normalize();
                    if(direction.lengthSquared()<0.01)direction=new Vector(0,0,1);
                    Location behind=targetLocation.clone().subtract(direction.multiply(preferredDistance));
                    Vector lateral=new Vector(-direction.getZ(),0,direction.getX());
                    if(lateral.lengthSquared()>1.0E-6)behind.add(lateral.normalize().multiply(
                            coordinationAssignments.getOrDefault(actorKey,
                                    PhantomCoordinationPolicy.single()).lateralOffset()));
                    behind.setY(targetLocation.getY());
                    moveToward(actor,behind,0.55);
                }
            }else{
                Location followPoint=targetLocation.clone().add(1.5,0,0);
                if(actor.getLocation().distanceSquared(followPoint)>2.25)moveToward(actor,followPoint,0.65);
            }
        },1L+coordination.staggerTicks(),10L);
        tasks.put(key(phantom),task);return true;
    }

    private static boolean isTargetWatching(Player target,ArmorStand actor){
        Location eye=target.getEyeLocation(), point=actor.getLocation().clone().add(0,0.9,0);
        Vector look=eye.getDirection();
        return PhantomAwareness.isLookingAt(look.getX(),look.getY(),look.getZ(),
            eye.getX(),eye.getY(),eye.getZ(),point.getX(),point.getY(),point.getZ(),
            target.hasLineOfSight(actor),LOOK_CONE_DEGREES);
    }

    /**
     * While hidden, move toward a nearby safe position that blocks the target's view.
     * Candidate search is a fixed 24-position ring and never loads chunks.
     */
    private boolean seekCover(String actorKey,ArmorStand actor,Player target){
        Location targetEye=target.getEyeLocation();
        Location destination=coverDestinations.get(actorKey);
        if(destination!=null&&(destination.getWorld()!=actor.getWorld()
                ||!safeMovementSpot(destination)||clearView(destination,targetEye))){
            if(destination.getWorld()==actor.getWorld()&&safeMovementSpot(destination)
                    &&clearView(destination,targetEye))rememberCompromisedCover(actorKey,destination);
            coverDestinations.remove(actorKey);
            destination=null;
        }
        if(destination==null){
            Location origin=actor.getLocation();
            java.util.List<PhantomCoverPolicy.Candidate> candidates=new java.util.ArrayList<>();
            double[] radii={2.5,4.0,5.5};
            for(double radius:radii){
                for(int direction=0;direction<8;direction++){
                    double angle=(Math.PI*2.0*direction)/8.0;
                    Location candidate=origin.clone().add(Math.cos(angle)*radius,0,Math.sin(angle)*radius);
                    World world=candidate.getWorld();
                    boolean loaded=world!=null&&world.isChunkLoaded(candidate.getBlockX() >> 4,candidate.getBlockZ() >> 4);
                    boolean safe=loaded&&safeMovementSpot(candidate)&&!pathBlocked(origin,candidate);
                    boolean rayAvailable=loaded&&lineChunksLoaded(candidate.clone().add(0,1.4,0),targetEye);
                    boolean concealed=safe&&rayAvailable&&!clearView(candidate,targetEye);
                    double distance=concealed?Math.sqrt(candidate.distanceSquared(target.getLocation())):Double.NaN;
                    String position=coverPositionKey(candidate);
                    boolean recent=recentCoverPositions.getOrDefault(actorKey,new java.util.LinkedHashSet<>()).contains(position)
                    ||EncounterMemoryPolicy.isCompromised(compromisedCoverPositions.get(actorKey),position);
                    candidates.add(new PhantomCoverPolicy.Candidate(candidate.getX(),candidate.getZ(),
                            distance,safe,concealed,recent));
                }
            }
            PhantomCoverPolicy.Candidate selected=PhantomCoverPolicy.choose(candidates);
            if(selected==null)return false;
            destination=origin.clone();
            destination.setX(selected.x());
            destination.setZ(selected.z());
            coverDestinations.put(actorKey,destination);
            rememberCoverPosition(actorKey,destination);
        }
        if(actor.getLocation().distanceSquared(destination)<=0.20)return true;
        if(!moveToward(actor,destination,0.55)){
            coverDestinations.remove(actorKey);
            return false;
        }
        return true;
    }

    /**
     * Repositions a phantom after an abandonment delay. Only already-loaded, safe,
     * concealed local candidates are considered; no chunk is loaded or block changed.
     */
    private boolean relocateAfterAbandonment(String actorKey,ArmorStand actor,Player target){
        Location targetEye=target.getEyeLocation();
        Location origin=actor.getLocation();
        java.util.List<PhantomCoverPolicy.Candidate> candidates=new java.util.ArrayList<>();
        double[] radii={5.0,6.5,8.0};
        for(double radius:radii){
            for(int direction=0;direction<8;direction++){
                double angle=(Math.PI*2.0*direction)/8.0;
                Location candidate=target.getLocation().clone().add(Math.cos(angle)*radius,0,
                        Math.sin(angle)*radius);
                candidate.setY(target.getLocation().getY());
                World world=candidate.getWorld();
                boolean loaded=world!=null&&world.isChunkLoaded(candidate.getBlockX()>>4,candidate.getBlockZ()>>4);
                boolean safe=loaded&&safeMovementSpot(candidate);
                boolean concealed=safe&&lineChunksLoaded(candidate.clone().add(0,1.4,0),targetEye)
                        &&!clearView(candidate,targetEye);
                double distance=concealed?Math.sqrt(candidate.distanceSquared(target.getLocation())):Double.NaN;
                String position=coverPositionKey(candidate);
                boolean recent=recentCoverPositions.getOrDefault(actorKey,new java.util.LinkedHashSet<>()).contains(position)
                        ||EncounterMemoryPolicy.isCompromised(compromisedCoverPositions.get(actorKey),position);
                candidates.add(new PhantomCoverPolicy.Candidate(candidate.getX(),candidate.getZ(),
                        distance,safe,concealed,recent));
            }
        }
        PhantomCoverPolicy.Candidate selected=PhantomCoverPolicy.choose(candidates);
        if(selected==null)return false;
        Location destination=target.getLocation().clone();
        destination.setX(selected.x());destination.setZ(selected.z());
        if(!safeMovementSpot(destination))return false;
        if(!actor.teleport(destination))return false;
        face(actor,target.getLocation());
        coverDestinations.remove(actorKey);
        rememberCoverPosition(actorKey,destination);
        return true;
    }

    private boolean tryOrbitAfterDiscovery(String actorKey,ArmorStand actor,Player target){
        Location lastSeen=lastSeenActorLocations.get(actorKey);
        if(lastSeen==null)return false;
        if(lastSeen.getWorld()!=target.getWorld()){
            lastSeenActorLocations.remove(actorKey);return false;
        }
        Location targetLocation=target.getLocation();
        int side=orbitSides.getOrDefault(actorKey,1);
        double[] point=PhantomBehaviourPolicy.orbitPoint(targetLocation.getX(),targetLocation.getZ(),
                lastSeen.getX(),lastSeen.getZ(),side,3.0,orbitAngleOffsets.getOrDefault(actorKey,0.0));
        Location orbit=targetLocation.clone();
        orbit.setX(point[0]);orbit.setZ(point[1]);orbit.setY(targetLocation.getY());
        if(actor.getLocation().distanceSquared(orbit)<=0.45*0.45){
            lastSeenActorLocations.remove(actorKey);return false;
        }
        if(!safeMovementSpot(orbit)||pathBlocked(actor.getLocation(),orbit)){
            lastSeenActorLocations.remove(actorKey);orbitSides.remove(actorKey);return false;
        }
        return moveToward(actor,orbit,0.45);
    }

    private static String coverPositionKey(Location location){
        return location.getWorld().getUID()+":"+location.getBlockX()+":"+location.getBlockY()+":"+location.getBlockZ();
    }

    private void rememberCoverPosition(String actorKey,Location location){
        java.util.LinkedHashSet<String> recent=recentCoverPositions.computeIfAbsent(actorKey,k->new java.util.LinkedHashSet<>());
        EncounterMemoryPolicy.remember(recent,coverPositionKey(location),6);
    }

    private void recordPlayerSearchDirection(String actorKey,Vector direction){
        if(direction==null||!Double.isFinite(direction.getX())||!Double.isFinite(direction.getZ())
                ||Math.hypot(direction.getX(),direction.getZ())<1.0E-9)return;
        int sector=EncounterMemoryPolicy.directionSector(direction.getX(),direction.getZ());
        Integer previous=lastSearchSector.put(actorKey,sector);
        if(previous==null||previous!=sector){
            java.util.LinkedHashSet<Integer> history=recentSearchDirections.computeIfAbsent(
                    actorKey,k->new java.util.LinkedHashSet<>());
            EncounterMemoryPolicy.rememberSearchDirection(history,sector,8);
        }
    }

    private void rememberCompromisedCover(String actorKey,Location location){
        if(location==null||location.getWorld()==null)return;
        java.util.LinkedHashSet<String> history=compromisedCoverPositions.computeIfAbsent(
                actorKey,k->new java.util.LinkedHashSet<>());
        EncounterMemoryPolicy.remember(history,coverPositionKey(location),8);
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

    /** True when the target has a clear view of any nearby active phantom proxy. */
    public boolean isTargetWatchingNearby(Player target, double radius) {
        if (target == null || !target.isOnline() || !Double.isFinite(radius) || radius <= 0) return false;
        double radiusSquared = radius * radius;
        for (ArmorStand actor : actors.values()) {
            if (actor == null || !actor.isValid() || !actor.isVisible()
                    || actor.getWorld() != target.getWorld()) continue;
            if (actor.getLocation().distanceSquared(target.getLocation()) > radiusSquared) continue;
            if (isTargetWatching(target, actor)) return true;
        }
        return false;
    }

    /** Briefly steps sideways from cover only when the destination is safe and exposes a clear view. */
    public boolean peek(String phantom,Player target){
        stopTask(phantom);
        if(target==null||!target.isOnline())return false;
        ArmorStand existing=actors.get(key(phantom));
        Location spawn=target.getLocation().clone().subtract(target.getLocation().getDirection().clone().multiply(3.0));
        Location origin=(existing==null||!existing.isValid())?spawn:existing.getLocation().clone();
        if(origin.getWorld()!=target.getWorld()||clearView(origin,target.getEyeLocation()))return false;
        java.util.List<PhantomPeek.Candidate> candidates=new java.util.ArrayList<>();
        Location targetEye=target.getEyeLocation();
        double[] sideDistances={0.9,1.5,2.1};
        for(double sideDistance:sideDistances){
            for(PhantomPeek.Offset offset:PhantomPeek.sideOffsets(origin.getX(),origin.getZ(),
                    target.getLocation().getX(),target.getLocation().getZ(),sideDistance)){
                for(double forward:new double[]{-0.55,0.55}){
                    Vector toward=target.getLocation().toVector().subtract(origin.toVector()).setY(0);
                    if(toward.lengthSquared()>1.0E-6)toward.normalize().multiply(forward);
                    Location candidate=origin.clone().add(offset.x()+toward.getX(),0,offset.z()+toward.getZ());
                    boolean loaded=candidate.getWorld()!=null&&candidate.getWorld().isChunkLoaded(candidate.getBlockX() >> 4,candidate.getBlockZ() >> 4);
                    boolean safe=loaded&&safePeekSpot(candidate)&&!pathBlocked(origin,candidate);
                    boolean visible=safe&&clearView(candidate,targetEye);
                    double targetDistance=visible?Math.sqrt(candidate.distanceSquared(target.getLocation())):Double.NaN;
                    String positionKey=peekPositionKey(candidate);
                    boolean recent=recentPeekPositions.getOrDefault(key(phantom),new java.util.LinkedHashSet<>()).contains(positionKey);
                    candidates.add(new PhantomPeek.Candidate(candidate.getX(),candidate.getZ(),
                            targetDistance,safe,visible,recent));
                }
            }
        }
        PhantomPeek.Candidate selected=PhantomPeek.choose(candidates);
        if(selected==null)return false;
        Location chosen=origin.clone();
        chosen.setX(selected.x());
        chosen.setZ(selected.z());
        final ArmorStand actor=(existing==null||!existing.isValid())?ensureActor(phantom,chosen):existing;
        bindActorViewer(actor, target);
        if(!actor.teleport(chosen))return false;
        rememberPeekPosition(phantom,chosen);
        face(actor,target.getLocation());
        String actorKey = key(phantom);
        activeTargets.track(phantom, target.getUniqueId());
        BukkitTask task = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            tasks.remove(actorKey);
            activeTargets.clear(phantom);
            if (target.isOnline() && actor.isValid()
                    && actor.getWorld() == origin.getWorld() && safePeekSpot(origin)) {
                actor.teleport(origin);
            } else {
                remove(phantom);
            }
        }, 30L);
        tasks.put(actorKey, task);
        return true;
    }

    private static boolean safePeekSpot(Location location){
        if(location.getWorld()==null)return false;
        World world=location.getWorld();
        if(location.getY()<world.getMinHeight()||location.getY()>=world.getMaxHeight()-1
                ||!world.getWorldBorder().isInside(location)||!world.isChunkLoaded(location.getBlockX() >> 4,location.getBlockZ() >> 4))return false;
        org.bukkit.block.Block feet=location.getBlock();
        org.bukkit.block.Block head=feet.getRelative(0,1,0);
        org.bukkit.block.Block floor=feet.getRelative(0,-1,0);
        Material floorType=floor.getType();
        return feet.isPassable()&&head.isPassable()&&!feet.isLiquid()&&!head.isLiquid()
                &&floorType.isSolid()&&!floor.isLiquid()&&!isHazard(floorType)
                &&!isHazard(feet.getType())&&!isHazard(head.getType());
    }

    private static String peekPositionKey(Location location){
        return location.getBlockX()+":"+location.getBlockY()+":"+location.getBlockZ();
    }

    private void rememberPeekPosition(String phantom,Location location){
        String actorKey=key(phantom);
        java.util.LinkedHashSet<String> recent=recentPeekPositions.computeIfAbsent(actorKey,k->new java.util.LinkedHashSet<>());
        recent.remove(peekPositionKey(location));
        recent.add(peekPositionKey(location));
        while(recent.size()>6)recent.remove(recent.iterator().next());
    }

    private static boolean clearView(Location from,Location to){
        Location eye=from.clone().add(0,1.4,0);
        Vector delta=to.toVector().subtract(eye.toVector());
        double distance=delta.length();
        if(distance<1.0E-6)return true;
        if(!lineChunksLoaded(eye,to))return false;
        RayTraceResult hit=from.getWorld().rayTraceBlocks(eye,delta.multiply(1.0/distance),
                distance,FluidCollisionMode.NEVER,true);
        return hit==null||hit.getHitBlock()==null;
    }

    public boolean stare(String phantom,Player target){
        if (target == null || !target.isOnline()) return false;
        Location preferred = target.getLocation().clone().subtract(
                target.getLocation().getDirection().clone().multiply(4.0));
        Location spawn = safeSpawnNear(target, preferred);
        if (spawn == null) return false;
        stopTask(phantom);
        ArmorStand actor = ensureActor(phantom, spawn);
        bindActorViewer(actor, target);
        if (!actor.teleport(spawn)) {
            remove(phantom);
            return false;
        }
        face(actor,target.getLocation());
        activeTargets.track(phantom,target.getUniqueId());
        BukkitTask task=Bukkit.getScheduler().runTaskTimer(plugin,()->{
            if(TargetLifecyclePolicy.shouldRemoveProxy(target.isOnline(),actor.isValid())||actor.getWorld()!=target.getWorld()){remove(phantom);return;}
            face(actor,target.getLocation());
        },1L,5L);
        tasks.put(key(phantom),task);return true;
    }
    /** Runs a validated built-in scene. The only world change is its guarded, temporary, plugin-owned clue sign. */
    public boolean playScene(String phantom, Player target, PhantomScene scene) {
        if (target == null || !target.isOnline() || scene == null || !plugin.isEnabled()) return false;
        stopTask(phantom);
        sceneTargets.track(phantom, target.getUniqueId());
        Set<String> peers=sceneTargets.matching(target.getUniqueId());
        for(String peer:peers)sceneRanks.put(peer,
                PhantomCoordinationPolicy.assign(peers,peer).rank());
        runSceneStep(phantom, target, scene, 0);
        return true;
    }

    private void runSceneStep(String phantom, Player target, PhantomScene scene, int index) {
        if (index >= scene.steps().size()) {
            sceneTargets.clear(phantom);
            sceneRanks.remove(key(phantom));
            sceneTasks.remove(key(phantom));
            return;
        }
        PhantomScene.Step step = scene.steps().get(index);
        BukkitTask task = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            sceneTasks.remove(key(phantom));
            if (!target.isOnline() || !plugin.isEnabled() || !sceneTargets.matching(target.getUniqueId()).contains(key(phantom))) {
                stopTask(phantom);
                return;
            }
            boolean sceneEffectsAllowed = SceneEffectPolicy.allowsSceneEffects(
                target.hasPermission("secretplayer.scene-effects-opt-out"));
        switch (step.action()) {
                case APPROACH_TARGET -> {
                    Location targetLocation=target.getLocation();
                    Vector direction=targetLocation.getDirection().clone().setY(0).normalize();
                    if(direction.lengthSquared()<1.0E-6)direction=new Vector(0,0,1);
                    Location destination=targetLocation.clone().subtract(direction.multiply(2.5));
                    int rank=sceneRanks.getOrDefault(key(phantom),0);
                    int count=Math.max(1,sceneTargets.matching(target.getUniqueId()).size());
                    Vector lateral=new Vector(-direction.getZ(),0,direction.getX());
                    if(lateral.lengthSquared()>1.0E-6)destination.add(lateral.normalize().multiply(
                            PhantomChoreographyPolicy.approachLaneOffset(rank,count)));
                    if (!safeMovementSpot(destination)) {
                        stopTask(phantom);
                        return;
                    }
                    ArmorStand actor = ensureActor(phantom, destination);
                    bindActorViewer(actor, target);
                    actor.teleport(destination);
                    setActorVisible(actor, true);
                    face(actor, target.getLocation());
                }
                case FOOTSTEP -> {
                    if (!sceneEffectsAllowed) break;
                    Location behind=target.getLocation().clone();
                    Vector direction=behind.getDirection().setY(0);
                    if(direction.lengthSquared()>1.0E-6)behind.subtract(direction.normalize().multiply(2.0));
                    target.playSound(behind,Sound.BLOCK_GRASS_STEP,0.45f,0.75f);
                }
                case WHISPER -> {
                    if (sceneEffectsAllowed) target.playSound(target.getLocation(), Sound.ENTITY_PHANTOM_AMBIENT, 0.45f, 0.65f);
                }
                case GLASS_TAP -> {
                    if (!sceneEffectsAllowed) break;
                    Location soundAt = target.getLocation().clone().add(
                            target.getLocation().getDirection().getX() * -2.0, 1.0,
                            target.getLocation().getDirection().getZ() * -2.0);
                    target.playSound(soundAt, Sound.BLOCK_GLASS_HIT, 0.55f, 0.65f);
                    ArmorStand actor = actors.get(key(phantom));
                    if (actor != null && actor.isValid()) face(actor, soundAt);
                }
                case DOOR_CREAK -> {
                    if (!sceneEffectsAllowed) break;
                    Block door = findNearbyDoor(target.getLocation(), 4);
                    Location soundAt = door == null
                            ? target.getLocation()
                            : door.getLocation().add(0.5, 0.5, 0.5);
                    Sound creak = door != null && door.getType() == Material.IRON_DOOR
                            ? Sound.BLOCK_IRON_DOOR_OPEN
                            : Sound.BLOCK_WOODEN_DOOR_OPEN;
                    target.playSound(soundAt, creak, 0.55f, 0.65f);
                    ArmorStand actor = actors.get(key(phantom));
                    if (actor != null && actor.isValid()) face(actor, soundAt);
                }
                case BLINDNESS_PULSE -> {
                    if (!sceneEffectsAllowed) break;
                    int ticks = SceneEffectPolicy.boundedBlindnessTicks(
                            plugin.getConfig().getInt("scenes.blindness-pulse-ticks",
                                    SceneEffectPolicy.DEFAULT_BLINDNESS_TICKS));
                    target.addPotionEffect(new org.bukkit.potion.PotionEffect(
                            org.bukkit.potion.PotionEffectType.BLINDNESS, ticks, 0, false, false, true));
                    target.playSound(target.getLocation(), Sound.ENTITY_WARDEN_HEARTBEAT, 0.45f, 0.75f);
                }
                case AMBIENT_SOUND -> {
                    if (sceneEffectsAllowed) target.playSound(target.getLocation(), Sound.AMBIENT_CAVE, 0.35f, 0.65f);
                }
                case PARTICLE_BURST -> {
                    if (sceneEffectsAllowed) target.getWorld().spawnParticle(Particle.ASH,
                            target.getLocation().clone().add(0, 1.0, 0), 10, 0.35, 0.35, 0.35, 0.01, target);
                }
                case SHOW_TITLE -> {
                    if (sceneEffectsAllowed) target.showTitle(net.kyori.adventure.title.Title.title(
                            Component.text(step.text()), Component.empty()));
                }
                case SHOW_ACTION_BAR -> {
                    if (sceneEffectsAllowed) target.sendActionBar(Component.text(step.text()));
                }
                case KNOCK -> {
                    if (!sceneEffectsAllowed) break;
                    Block door = findNearbyDoor(target.getLocation(), 4);
                    Location soundAt = door == null
                            ? target.getLocation()
                            : door.getLocation().add(0.5, 0.5, 0.5);
                    Sound knockSound = door != null && door.getType() == Material.IRON_DOOR
                            ? Sound.BLOCK_IRON_DOOR_CLOSE
                            : Sound.BLOCK_WOODEN_DOOR_CLOSE;
                    target.playSound(soundAt, knockSound, 0.8f, 0.75f);
                    ArmorStand actor = actors.get(key(phantom));
                    if (actor != null && actor.isValid()) face(actor, soundAt);
                }
                case WAIT -> { /* Deliberate silence. */ }
                case LEAVE_SIGN -> {
                    if (!placeSceneSign(phantom, target, step.text())) {
                        ArmorStand actor = actors.get(key(phantom));
                        if (actor != null && actor.isValid()) {
                            actor.setCustomName("§7" + step.text());
                            actor.setCustomNameVisible(true);
                        }
                    }
                }
                case VANISH -> {
                    ArmorStand actor = actors.remove(key(phantom));
                    if (actor != null) {
                        actorViewers.remove(actor.getUniqueId());
                        if (actor.isValid()) actor.remove();
                    }
                    stopIdleAnimation(key(phantom));
                    sceneTargets.clear(phantom);
                    sceneRanks.remove(key(phantom));
                }
            }
            if (index + 1 < scene.steps().size()) runSceneStep(phantom, target, scene, index + 1);
            else {
                sceneTargets.clear(phantom);
                sceneRanks.remove(key(phantom));
                sceneTasks.remove(key(phantom));
            }
        }, PhantomChoreographyPolicy.boundedDelay(step.delayTicks(),step.action(),
                sceneRanks.getOrDefault(key(phantom),0)));
        sceneTasks.put(key(phantom), task);
    }

    /** Finds the closest lower half of a nearby door without loading chunks or changing block state. */
    private static Block findNearbyDoor(Location center, int radius) {
        World world = center.getWorld();
        if (world == null) return null;
        Block best = null;
        double bestDistance = Double.MAX_VALUE;
        int baseX = center.getBlockX(), baseY = center.getBlockY(), baseZ = center.getBlockZ();
        for (int x = -radius; x <= radius; x++) {
            for (int y = -2; y <= 2; y++) {
                for (int z = -radius; z <= radius; z++) {
                    Block candidate = world.getBlockAt(baseX + x, baseY + y, baseZ + z);
                    if (!candidate.getChunk().isLoaded() || !(candidate.getBlockData() instanceof Door door)
                            || door.getHalf() != Bisected.Half.BOTTOM) continue;
                    double distance = candidate.getLocation().add(0.5, 0.5, 0.5)
                            .distanceSquared(center);
                    if (distance < bestDistance) {
                        best = candidate;
                        bestDistance = distance;
                    }
                }
            }
        }
        return best;
    }

    /** Removes stale plugin-owned scene signs from a chunk as it loads. Edited signs are left untouched. */
    public void cleanupOwnedSigns(Chunk chunk) {
        for (org.bukkit.block.BlockState state : chunk.getTileEntities()) {
            if (state instanceof Sign sign) cleanupOwnedSign(sign);
        }
    }

    private boolean placeSceneSign(String phantom, Player target, String text) {
        Location base = target.getLocation();
        int[][] offsets = {{1,0},{-1,0},{0,1},{0,-1},{2,0},{-2,0},{0,2},{0,-2}};
        for (int[] offset : offsets) {
            Block block = base.getBlock().getRelative(offset[0], 0, offset[1]);
            Block floor = block.getRelative(0, -1, 0);
            Block head = block.getRelative(0, 1, 0);
            if (!block.getChunk().isLoaded() || block.getType() != Material.AIR
                    || head.getType() != Material.AIR || !floor.getType().isSolid()
                    || block.isLiquid() || head.isLiquid() || floor.isLiquid()
                    || !block.getWorld().getWorldBorder().isInside(block.getLocation())) continue;
            BlockPlaceEvent event = new BlockPlaceEvent(block, block.getState(), floor,
                    new ItemStack(Material.OAK_SIGN), target, true, EquipmentSlot.HAND);
            Bukkit.getPluginManager().callEvent(event);
            if (event.isCancelled() || !event.canBuild() || block.getType() != Material.AIR) continue;
            block.setType(Material.OAK_SIGN, false);
            if (!(block.getState() instanceof Sign sign)) { block.setType(Material.AIR, false); continue; }
            sign.getPersistentDataContainer().set(sceneSignKey, PersistentDataType.STRING, text);
            sign.getSide(Side.FRONT).line(0, Component.text(text));
            if (!sign.update(true, false)) { block.setType(Material.AIR, false); continue; }
            String actorKey = key(phantom);
            sceneSigns.put(actorKey, block.getLocation());
            BukkitTask old = sceneSignTasks.remove(actorKey);
            if (old != null) old.cancel();
            sceneSignTasks.put(actorKey, Bukkit.getScheduler().runTaskLater(plugin, () -> {
                Location location = sceneSigns.remove(actorKey);
                sceneSignTasks.remove(actorKey);
                if (location != null && location.getWorld() != null && location.getChunk().isLoaded()) {
                    cleanupOwnedSign(location.getBlock().getState());
                }
            }, boundedConfig("scenes.sign-lifetime-seconds",300,30,3600)*20L));
            return true;
        }
        return false;
    }

    private void cleanupOwnedSign(org.bukkit.block.BlockState state) {
        if (!(state instanceof Sign sign)) return;
        String expected = sign.getPersistentDataContainer().get(sceneSignKey, PersistentDataType.STRING);
        if (expected == null) return;
        List<String> frontLines = new java.util.ArrayList<>(4);
        List<String> backLines = new java.util.ArrayList<>(4);
        for (int line = 0; line < 4; line++) {
            frontLines.add(sign.getSide(Side.FRONT).getLine(line));
            backLines.add(sign.getSide(Side.BACK).getLine(line));
        }
        if (SceneSignOwnershipPolicy.isUnedited(expected, frontLines, backLines)) {
            sign.getBlock().setType(Material.AIR, false);
        } else {
            sign.getPersistentDataContainer().remove(sceneSignKey);
            sign.update(true, false);
        }
    }

    private void cleanupSceneSign(String phantom) {
        String actorKey = key(phantom);
        BukkitTask task = sceneSignTasks.remove(actorKey);
        if (task != null) task.cancel();
        Location location = sceneSigns.remove(actorKey);
        if (location != null && location.getWorld() != null && location.getChunk().isLoaded()) {
            cleanupOwnedSign(location.getBlock().getState());
        }
    }

    private FocusedEncounter activeFocus(java.util.UUID targetId){
        FocusedEncounter focus=focusedEncounters.get(targetId);
        if(focus==null)return null;
        if(System.nanoTime()>=focus.expiresAtNanos()){
            focusedEncounters.remove(targetId);
            return null;
        }
        return focus;
    }

    public int calm(Player target){Set<String> stalkers=stalkTargets.matching(target.getUniqueId());for(String p:stalkers)stopTask(p);return stalkers.size();}

    /** Stops every persistent behaviour assigned to a player who died or disconnected. */
    public int stopTarget(java.util.UUID targetId){
        focusedEncounters.remove(targetId);
        sharedEncounterMemory.remove(targetId);
        Set<String> assigned = TargetLifecyclePolicy.collectAssigned(
                activeTargets.matching(targetId), sceneTargets.matching(targetId));
        // Target-owned proxies should disappear, not remain stranded where the
        // player disconnected, died, or changed worlds.
        for (String phantom : assigned) remove(phantom);
        return assigned.size();
    }
    public boolean goTo(String phantom, World world, double x, double y, double z) {
        if (world == null) return false;
        Location destination = new Location(world, x, y, z);
        boolean chunkLoaded = world.isChunkLoaded(destination.getBlockX() >> 4,
                destination.getBlockZ() >> 4);
        boolean insideBorder = world.getWorldBorder().isInside(destination);
        boolean safePosition = chunkLoaded && safeMovementSpot(destination);
        if (!PhantomGotoPolicy.isAllowed(x, y, z, world.getMinHeight(), world.getMaxHeight(),
                insideBorder, chunkLoaded, safePosition)) {
            return false;
        }

        // Validate before cancelling the current behaviour. An invalid destination
        // must not load/generate a chunk or interrupt a working phantom.
        stopTask(phantom);
        ArmorStand actor = ensureActor(phantom, destination);
        Player nearestViewer = world.getPlayers().stream()
                .min(java.util.Comparator.comparingDouble(p -> p.getLocation().distanceSquared(destination)))
                .orElse(null);
        if (nearestViewer != null) bindActorViewer(actor, nearestViewer);
        if (!actor.teleport(destination)) {
            remove(phantom);
            return false;
        }
        return true;
    }
    public boolean hold(String phantom,Material material,Location spawnAt){
        if (material == null || !material.isItem() || spawnAt == null
                || spawnAt.getWorld() == null) return false;
        Player nearestTarget = spawnAt.getWorld().getPlayers().stream()
                .min(java.util.Comparator.comparingDouble(p -> p.getLocation().distanceSquared(spawnAt)))
                .orElse(null);
        Location spawn = nearestTarget == null
                ? (safeMovementSpot(spawnAt) ? spawnAt.clone() : null)
                : safeSpawnNear(nearestTarget, spawnAt);
        if (spawn == null) return false;
        stopTask(phantom);
        ArmorStand actor = ensureActor(phantom, spawn);
        if (nearestTarget != null) bindActorViewer(actor, nearestTarget);
        if (!actor.teleport(spawn)) {
            remove(phantom);
            return false;
        }
        actor.getEquipment().setItemInMainHand(new ItemStack(material));
        syncClientEquipment(actor);
        return true;
    }
    public void stop(String phantom){stopTask(phantom);}
    public void remove(String phantom){stopTask(phantom);stopIdleAnimation(key(phantom));recentPeekPositions.remove(key(phantom));recentCoverPositions.remove(key(phantom));ArmorStand a=actors.get(key(phantom));if(a!=null){destroyClientPlayer(a.getUniqueId());actors.remove(key(phantom));actorViewers.remove(a.getUniqueId());if(a.isValid())a.remove();}}
    /**
     * Removes proxies whose backing chunk is unloading. A proxy must not leave
     * a running encounter task behind while its entity is temporarily absent.
     */
    public int removeActorsInChunk(Chunk chunk) {
        if (chunk == null) return 0;
        java.util.UUID worldId = chunk.getWorld().getUID();
        int removed = 0;
        for (Map.Entry<String, ArmorStand> entry : Map.copyOf(actors).entrySet()) {
            ArmorStand actor = entry.getValue();
            if (actor == null || !actor.isValid()) {
                remove(entry.getKey());
                removed++;
                continue;
            }
            Location location = actor.getLocation();
            if (location.getWorld() != null
                    && location.getWorld().getUID().equals(worldId)
                    && location.getBlockX() >> 4 == chunk.getX()
                    && location.getBlockZ() >> 4 == chunk.getZ()) {
                remove(entry.getKey());
                removed++;
            }
        }
        return removed;
    }

    public void removeAll(){for(String n:Set.copyOf(actors.keySet()))remove(n);}
    public void shutdown(){
        for(BukkitTask t:tasks.values())t.cancel();tasks.clear();
        for(BukkitTask t:sceneTasks.values())t.cancel();sceneTasks.clear();
        for (String phantom : Set.copyOf(sceneSigns.keySet())) cleanupSceneSign(phantom);
        for(BukkitTask t:sceneSignTasks.values())t.cancel();sceneSignTasks.clear();watchedRetreats.clear();lookAwayUpdates.clear();previousTargetLocations.clear();lastSeenActorLocations.clear();orbitSides.clear();stalkPauseUpdates.clear();distantWatchUpdates.clear();stalkUpdateSamples.clear();
        focusedEncounters.clear();sharedEncounterMemory.clear();
        stalkPauseSeeds.clear();coordinationAssignments.clear();sceneRanks.clear();sceneTargets.clearAll();encounterAbandonUpdates.clear();discoveryCounts.clear();recentPeekPositions.clear();coverDestinations.clear();recentCoverPositions.clear();compromisedCoverPositions.clear();orbitAngleOffsets.clear();stalkTargets.clearAll();activeTargets.clearAll();
        for(BukkitTask animation:idleAnimations.values())animation.cancel();idleAnimations.clear();
        for (java.util.UUID actorId : Set.copyOf(activeClientPlayers)) destroyClientPlayer(actorId);
        for(ArmorStand a:actors.values())if(a.isValid())a.remove();actors.clear();actorViewers.clear();
        for (BukkitTask task : clientPlayerSyncTasks.values()) task.cancel();
        clientPlayerSyncTasks.clear(); activeClientPlayers.clear(); clientPlayerViewers.clear();
    }
    private int boundedConfig(String path, int fallback, int minimum, int maximum) {
        return Math.max(minimum, Math.min(maximum, plugin.getConfig().getInt(path, fallback)));
    }

    private boolean moveToward(ArmorStand actor,Location destination,double maxStep){
        Location current=actor.getLocation();
        if(current.getWorld()!=destination.getWorld())return safeMovementSpot(destination)&&actor.teleport(destination);
        PhantomMovement.Step step=PhantomMovement.step(current.getX(),current.getY(),current.getZ(),
            destination.getX(),destination.getY(),destination.getZ(),maxStep);
        Location next=current.clone();next.setX(step.x());next.setY(step.y());next.setZ(step.z());
        double dx=next.getX()-current.getX(), dz=next.getZ()-current.getZ();
        if(Math.hypot(dx,dz)>1.0E-6)next.setYaw(PhantomMovement.smoothYaw(current.getYaw(),PhantomMovement.yawToward(dx,dz),28.0f));
        if (safeMovementSpot(next) && !pathBlocked(current, next)) return actor.teleport(next);

        // A direct step can be blocked by a corner even when a safe route exists.
        // Try bounded side-steps; each candidate is still checked for loaded chunks,
        // safe floor/headroom, hazards, world border, and a clear movement segment.
        for (PhantomMovement.Step detour : PhantomMovement.detourSteps(
                current.getX(), current.getY(), current.getZ(),
                destination.getX(), destination.getZ(), maxStep)) {
            Location alternative = current.clone();
            alternative.setX(detour.x());
            alternative.setY(detour.y());
            alternative.setZ(detour.z());
            double sideX = alternative.getX() - current.getX();
            double sideZ = alternative.getZ() - current.getZ();
            alternative.setYaw(PhantomMovement.smoothYaw(current.getYaw(),
                    PhantomMovement.yawToward(sideX, sideZ), 28.0f));
            if (safeMovementSpot(alternative) && !pathBlocked(current, alternative)
                    && actor.teleport(alternative)) return true;
        }
        // If short detours cannot progress, try a small, deterministic A* search.
        // Every node and edge is validated against the live world without loading chunks.
        BoundedPathfinder.Node start = new BoundedPathfinder.Node(current.getBlockX(),
                current.getBlockY(), current.getBlockZ());
        BoundedPathfinder.Node goal = new BoundedPathfinder.Node(destination.getBlockX(),
                destination.getBlockY(), destination.getBlockZ());
        var route = BoundedPathfinder.nextStep(start, goal, 8, 2, 200,
                node -> safeMovementSpot(current.clone().set(node.x() + 0.5,
                        node.y() + 0.01, node.z() + 0.5)),
                (from, to) -> {
                    Location a = current.clone().set(from.x() + 0.5, from.y() + 0.01, from.z() + 0.5);
                    Location b = current.clone().set(to.x() + 0.5, to.y() + 0.01, to.z() + 0.5);
                    return !pathBlocked(a, b, to.y() > from.y());
                });
        if (route.isPresent()) {
            Location waypoint = current.clone().set(route.get().x() + 0.5,
                    route.get().y() + 0.01, route.get().z() + 0.5);
            PhantomMovement.Step routed = PhantomMovement.step(current.getX(), current.getY(), current.getZ(),
                    waypoint.getX(), waypoint.getY(), waypoint.getZ(), maxStep);
            Location nextRouteStep = current.clone().set(routed.x(), routed.y(), routed.z());
            double routeX = nextRouteStep.getX() - current.getX(), routeZ = nextRouteStep.getZ() - current.getZ();
            if (Math.hypot(routeX, routeZ) > 1.0E-6) nextRouteStep.setYaw(
                    PhantomMovement.smoothYaw(current.getYaw(), PhantomMovement.yawToward(routeX, routeZ), 28.0f));
            if (safeMovementSpot(nextRouteStep)
                    && !pathBlocked(current, nextRouteStep,
                    nextRouteStep.getBlockY() > current.getBlockY())
                    && actor.teleport(nextRouteStep)) return true;
        }
        return false;
    }
    private Location safeSpawnNear(Player target, Location preferred) {
        if (target == null || !target.isOnline() || preferred == null
                || preferred.getWorld() != target.getWorld()) return null;
        if (safeMovementSpot(preferred)) return preferred.clone();

        Location base = target.getLocation().clone();
        base.setY(Math.floor(base.getY()) + 0.01);
        for (PhantomSpawnPolicy.Offset offset : PhantomSpawnPolicy.fallbackOffsets()) {
            Location candidate = base.clone().add(offset.x(), 0, offset.z());
            if (safeMovementSpot(candidate)) return candidate;
        }
        return null;
    }

    private static boolean safeMovementSpot(Location location){
        if(location.getWorld()==null)return false;
        World world=location.getWorld();
        if(location.getY()<world.getMinHeight()||location.getY()>=world.getMaxHeight()-1
                ||!world.getWorldBorder().isInside(location)||!world.isChunkLoaded(location.getBlockX() >> 4,location.getBlockZ() >> 4))return false;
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

    /** Checks every chunk crossed by a short ray without asking Bukkit to load it. */
    private static boolean lineChunksLoaded(Location from,Location to){
        if(from.getWorld()==null||from.getWorld()!=to.getWorld())return false;
        double distance=from.distance(to);
        int samples=Math.max(1,(int)Math.ceil(distance*2.0));
        for(int i=0;i<=samples;i++){
            double t=(double)i/samples;
            int x=(int)Math.floor(from.getX()+(to.getX()-from.getX())*t);
            int z=(int)Math.floor(from.getZ()+(to.getZ()-from.getZ())*t);
            if(!from.getWorld().isChunkLoaded(x >> 4,z >> 4))return false;
        }
        return true;
    }

    private static boolean pathBlocked(Location from, Location to) {
        return pathBlocked(from, to, false);
    }

    private static boolean pathBlocked(Location from, Location to, boolean allowStepRise) {
        Vector delta=to.toVector().subtract(from.toVector());double distance=delta.length();
        if(distance<1.0E-6)return false;
        if(!lineChunksLoaded(from,to))return true;
        Vector direction=delta.multiply(1.0/distance);World world=from.getWorld();
        for(double height:new double[]{0.45,1.45}){
            // A one-block rise may intersect the lower ray at the stair/block lip;
            // head-height clearance remains mandatory.
            if (allowStepRise && height < 1.0) continue;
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
        // Paper's per-viewer visibility prevents other players from seeing a proxy
        // intended for a single horror encounter. The target is explicitly shown below.
        stand.setVisibleByDefault(false);
        stand.setArms(true);stand.setBasePlate(false);applyAppearance(stand);actors.put(k,stand);startIdleAnimation(k,stand);return stand;
    }

    private void applyAppearance(ArmorStand stand) {
        var equipment = stand.getEquipment();
        if (equipment == null) return;
        equipment.setHelmet(appearanceArmor("phantom.appearance.helmet", "_HELMET"));
        equipment.setChestplate(appearanceArmor("phantom.appearance.chestplate", "_CHESTPLATE"));
        equipment.setLeggings(appearanceArmor("phantom.appearance.leggings", "_LEGGINGS"));
        equipment.setBoots(appearanceArmor("phantom.appearance.boots", "_BOOTS"));
        String handName = plugin.getConfig().getString("phantom.appearance.main-hand", "AIR");
        Material hand = Material.matchMaterial(handName == null ? "AIR" : handName.trim());
        if (hand == null || hand.isAir() || !hand.isItem()) hand = Material.AIR;
        equipment.setItemInMainHand(hand.isAir() ? null : new ItemStack(hand));
        equipment.setHelmetDropChance(0.0f);
        equipment.setChestplateDropChance(0.0f);
        equipment.setLeggingsDropChance(0.0f);
        equipment.setBootsDropChance(0.0f);
        equipment.setItemInMainHandDropChance(0.0f);
        stand.setHeadPose(new org.bukkit.util.EulerAngle(0.08, 0.0, 0.0));
        stand.setBodyPose(new org.bukkit.util.EulerAngle(0.0, 0.0, 0.035));
        stand.setRightArmPose(new org.bukkit.util.EulerAngle(-0.15, 0.0, -0.12));
        stand.setLeftArmPose(new org.bukkit.util.EulerAngle(-0.15, 0.0, 0.12));
    }


    private void startIdleAnimation(String actorKey, ArmorStand stand) {
        if (!plugin.getConfig().getBoolean("phantom.appearance.idle-animation", true)) return;
        BukkitTask previous = idleAnimations.remove(actorKey);
        if (previous != null) previous.cancel();
        final int[] phase = {PhantomIdleMotionPolicy.phaseOffset(actorKey)};
        final double amplitude = PhantomIdleMotionPolicy.amplitude(actorKey);
        BukkitTask task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!stand.isValid()) {
                BukkitTask current = idleAnimations.remove(actorKey);
                if (current != null) current.cancel();
                return;
            }
            phase[0] = (phase[0] + 1) % 120;
            double wave = Math.sin(phase[0] * Math.PI / 60.0);
            stand.setHeadPose(new org.bukkit.util.EulerAngle(0.08 + wave * 0.035 * amplitude,
                    0.0, wave * 0.025 * amplitude));
            stand.setBodyPose(new org.bukkit.util.EulerAngle(0.0, 0.0, wave * 0.018 * amplitude));
            stand.setRightArmPose(new org.bukkit.util.EulerAngle(-0.15 + wave * 0.025 * amplitude,
                    0.0, -0.12 - wave * 0.02 * amplitude));
            stand.setLeftArmPose(new org.bukkit.util.EulerAngle(-0.15 - wave * 0.025 * amplitude,
                    0.0, 0.12 + wave * 0.02 * amplitude));
        }, 2L, 5L);
        idleAnimations.put(actorKey, task);
    }

    private void stopIdleAnimation(String actorKey) {
        BukkitTask task = idleAnimations.remove(actorKey);
        if (task != null) task.cancel();
    }

    private ItemStack appearanceArmor(String path, String requiredSuffix) {
        String configured = plugin.getConfig().getString(path, "AIR");
        Material material = Material.matchMaterial(configured == null ? "AIR" : configured.trim());
        if (material == null || !material.isItem() || !material.name().endsWith(requiredSuffix)) {
            return null;
        }
        ItemStack item = new ItemStack(material);
        if (item.getItemMeta() instanceof org.bukkit.inventory.meta.LeatherArmorMeta leather) {
            leather.setColor(org.bukkit.Color.fromRGB(24, 24, 29));
            item.setItemMeta(leather);
        }
        return item;
    }

    private void bindActorViewer(ArmorStand actor, Player viewer) {
        if (actor == null || viewer == null || !viewer.isOnline()) return;
        actor.setVisible(true);
        actor.setCustomNameVisible(true);
        java.util.UUID previous = actorViewers.put(actor.getUniqueId(), viewer.getUniqueId());
        if (previous != null && !previous.equals(viewer.getUniqueId())) {
            destroyClientPlayer(actor.getUniqueId());
            Player oldViewer = Bukkit.getPlayer(previous);
            if (oldViewer != null) oldViewer.hideEntity(plugin, actor);
        }
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (!online.getUniqueId().equals(viewer.getUniqueId())) online.hideEntity(plugin, actor);
        }
        // Keep the ArmorStand as a safe fallback until the packet-backed player
        // entity has actually spawned successfully for this viewer.
        viewer.showEntity(plugin, actor);
        setActorVisible(actor, true);
    }

    private void setActorVisible(ArmorStand actor, boolean visible) {
        if (actor == null || !actor.isValid()) return;
        actor.setVisible(true);
        actor.setCustomNameVisible(true);
        java.util.UUID viewerId = actorViewers.get(actor.getUniqueId());
        if (viewerId == null) return;
        Player viewer = Bukkit.getPlayer(viewerId);
        if (viewer == null || !viewer.isOnline()) {
            destroyClientPlayer(actor.getUniqueId());
            return;
        }
        if (visible && spawnClientPlayer(actor, viewer)) {
            viewer.hideEntity(plugin, actor);
        } else {
            destroyClientPlayer(actor.getUniqueId());
            if (visible) viewer.showEntity(plugin, actor);
            else viewer.hideEntity(plugin, actor);
        }
    }

    private boolean spawnClientPlayer(ArmorStand actor, Player viewer) {
        if (!(plugin instanceof SecretPlayerPlugin secret) || secret.clientEntitySessions() == null) return false;
        if (!supportsPacketPlayer(viewer)) return false;
        java.util.UUID actorId = actor.getUniqueId();
        java.util.UUID phantomId = phantomIdFor(actor);
        if (phantomId == null) return false;
        try {
            if (!activeClientPlayers.contains(actorId)) {
                secret.clientEntitySessions().spawn(viewer.getUniqueId(), phantomId, clientPose(actor.getLocation()));
                activeClientPlayers.add(actorId);
                clientPlayerViewers.put(actorId, viewer.getUniqueId());
                try {
                    secret.clientEntitySessions().setEquipment(viewer.getUniqueId(), phantomId, clientEquipment(actor));
                    // A subtle hand swing makes the first reveal feel like a living player,
                    // rather than a static profile suddenly appearing.
                    secret.clientEntitySessions().animate(viewer.getUniqueId(), phantomId, 0);
                } catch (RuntimeException | LinkageError packetFailure) {
                    destroyClientPlayer(actorId);
                    throw packetFailure;
                }
                BukkitTask old = clientPlayerSyncTasks.remove(actorId);
                if (old != null) old.cancel();
                clientPlayerSyncTasks.put(actorId, Bukkit.getScheduler().runTaskTimer(plugin, () -> {
                    if (!actor.isValid() || !viewer.isOnline()
                            || !viewer.getUniqueId().equals(actorViewers.get(actorId))
                            || !activeClientPlayers.contains(actorId)) {
                        destroyClientPlayer(actorId);
                        return;
                    }
                    try {
                        if (secret.clientEntitySessions().update(viewer.getUniqueId(), phantomId,
                                clientPose(actor.getLocation())).isEmpty()) {
                            throw new IllegalStateException("Client phantom session disappeared during movement");
                        }
                    } catch (RuntimeException | LinkageError failure) {
                        activeClientPlayers.remove(actorId);
                        clientPlayerViewers.remove(actorId);
                        BukkitTask task = clientPlayerSyncTasks.remove(actorId);
                        if (task != null) task.cancel();
                        viewer.showEntity(plugin, actor);
                        plugin.getLogger().warning("Player-shaped phantom update failed; using ArmorStand fallback: "
                                + failure.getClass().getSimpleName());
                    }
                }, 1L, 2L));
            }
            return true;
        } catch (RuntimeException | LinkageError failure) {
            destroyClientPlayer(actorId);
            plugin.getLogger().warning("Player-shaped phantom spawn failed; using ArmorStand fallback: "
                    + failure.getClass().getSimpleName());
            return false;
        }
    }

    private void destroyClientPlayer(java.util.UUID actorId) {
        BukkitTask task = clientPlayerSyncTasks.remove(actorId);
        if (task != null) task.cancel();
        if (!activeClientPlayers.remove(actorId)) return;
        if (!(plugin instanceof SecretPlayerPlugin secret) || secret.clientEntitySessions() == null) return;
        java.util.UUID viewerId = clientPlayerViewers.remove(actorId);
        java.util.UUID phantomId = phantomIdForActorId(actorId);
        if (viewerId == null || phantomId == null) return;
        try {
            secret.clientEntitySessions().destroy(viewerId, phantomId);
        } catch (RuntimeException | LinkageError failure) {
            plugin.getLogger().warning("Player-shaped phantom cleanup will be retried by session service: "
                    + failure.getClass().getSimpleName());
        }
    }

    private boolean supportsPacketPlayer(Player viewer) {
        boolean geyserInstalled = false;
        org.bukkit.plugin.Plugin floodgate = null;
        for (org.bukkit.plugin.Plugin installed : plugin.getServer().getPluginManager().getPlugins()) {
            String name = installed.getName();
            if (name.equalsIgnoreCase("Geyser-Spigot") || name.equalsIgnoreCase("Geyser")
                    || name.startsWith("Geyser-")) geyserInstalled = true;
            if (name.equalsIgnoreCase("floodgate")) floodgate = installed;
        }

        boolean floodgateApiAvailable = false;
        boolean floodgatePlayer = false;
        if (floodgate != null) {
            try {
                Class<?> apiType = Class.forName("org.geysermc.floodgate.api.FloodgateApi",
                        true, floodgate.getClass().getClassLoader());
                Object api = apiType.getMethod("getInstance").invoke(null);
                Object result = apiType.getMethod("isFloodgatePlayer", java.util.UUID.class)
                        .invoke(api, viewer.getUniqueId());
                if (result instanceof Boolean detected) {
                    floodgateApiAvailable = true;
                    floodgatePlayer = detected;
                }
            } catch (ReflectiveOperationException | LinkageError | RuntimeException ignored) {
                // A detected but unusable Bedrock API must never break the encounter.
            }
        }
        return BedrockCompatibilityPolicy.usePacketPlayer(
                geyserInstalled, floodgateApiAvailable, floodgatePlayer);
    }

    private static Map<org.bukkit.inventory.EquipmentSlot, ItemStack> clientEquipment(ArmorStand actor) {
        var equipment = actor.getEquipment();
        Map<org.bukkit.inventory.EquipmentSlot, ItemStack> items =
                new java.util.EnumMap<>(org.bukkit.inventory.EquipmentSlot.class);
        if (equipment == null) return items;
        items.put(org.bukkit.inventory.EquipmentSlot.HAND, cloneItem(equipment.getItemInMainHand()));
        items.put(org.bukkit.inventory.EquipmentSlot.OFF_HAND, cloneItem(equipment.getItemInOffHand()));
        items.put(org.bukkit.inventory.EquipmentSlot.HEAD, cloneItem(equipment.getHelmet()));
        items.put(org.bukkit.inventory.EquipmentSlot.CHEST, cloneItem(equipment.getChestplate()));
        items.put(org.bukkit.inventory.EquipmentSlot.LEGS, cloneItem(equipment.getLeggings()));
        items.put(org.bukkit.inventory.EquipmentSlot.FEET, cloneItem(equipment.getBoots()));
        return items;
    }

    private static ItemStack cloneItem(ItemStack item) {
        return item == null ? new ItemStack(Material.AIR) : item.clone();
    }

    private void syncClientEquipment(ArmorStand actor) {
        java.util.UUID actorId = actor.getUniqueId();
        if (!activeClientPlayers.contains(actorId)
                || !(plugin instanceof SecretPlayerPlugin secret)
                || secret.clientEntitySessions() == null) return;
        java.util.UUID viewerId = clientPlayerViewers.get(actorId);
        java.util.UUID phantomId = phantomIdFor(actor);
        if (viewerId == null || phantomId == null) return;
        try {
            secret.clientEntitySessions().setEquipment(viewerId, phantomId, clientEquipment(actor));
        } catch (RuntimeException | LinkageError failure) {
            Player viewer = Bukkit.getPlayer(viewerId);
            destroyClientPlayer(actorId);
            if (viewer != null && actor.isValid()) viewer.showEntity(plugin, actor);
            plugin.getLogger().warning("Phantom equipment update failed; restored ArmorStand fallback: "
                    + failure.getClass().getSimpleName());
        }
    }

    private java.util.UUID phantomIdFor(ArmorStand actor) {
        for (Map.Entry<String, ArmorStand> entry : actors.entrySet()) {
            if (entry.getValue() == actor) return PhantomTabService.phantomUuid(entry.getKey());
        }
        return null;
    }

    private java.util.UUID phantomIdForActorId(java.util.UUID actorId) {
        for (Map.Entry<String, ArmorStand> entry : actors.entrySet()) {
            if (entry.getValue() != null && entry.getValue().getUniqueId().equals(actorId)) {
                return PhantomTabService.phantomUuid(entry.getKey());
            }
        }
        return null;
    }

    private static PhantomClientEntityPose clientPose(Location location) {
        return new PhantomClientEntityPose(location.getWorld().getKey().toString(),
                location.getX(), location.getY(), location.getZ(),
                location.getYaw(), location.getPitch(), location.getYaw());
    }
    private void stopTask(String phantom){
        cleanupSceneSign(phantom);
        String k=key(phantom);BukkitTask task=tasks.remove(k);if(task!=null)task.cancel();
        BukkitTask sceneTask=sceneTasks.remove(k);if(sceneTask!=null)sceneTask.cancel();
        watchedRetreats.remove(k);lookAwayUpdates.remove(k);distantWatchUpdates.remove(k);
        focusedEncounters.entrySet().removeIf(e->e.getValue().phantomKey().equals(k));
        compromisedCoverPositions.remove(k);orbitAngleOffsets.remove(k);
        recentSearchDirections.remove(k);lastSearchSector.remove(k);
        encounterAbandonUpdates.remove(k);discoveryCounts.remove(k);previousTargetLocations.remove(k);
        lastSeenActorLocations.remove(k);orbitSides.remove(k);coverDestinations.remove(k);
        stalkPauseUpdates.remove(k);stalkUpdateSamples.remove(k);stalkPauseSeeds.remove(k);
        coordinationAssignments.remove(k);sceneRanks.remove(k);
        java.util.UUID previousStalkTarget=stalkTargets.targetOf(k);
        stalkTargets.clear(k);
        if(previousStalkTarget!=null){
            Set<String> remainingStalkers=stalkTargets.matching(previousStalkTarget);
            if(remainingStalkers.isEmpty())sharedEncounterMemory.remove(previousStalkTarget);
            else for(String peer:remainingStalkers)coordinationAssignments.put(peer,
                    PhantomCoordinationPolicy.assign(remainingStalkers,peer));
        }
        sceneTargets.clear(k);activeTargets.clear(k);
        ArmorStand actor = actors.get(k);
        if (actor != null && actor.isValid()) {
            // Stopping movement restores visibility for the encounter's viewer;
            // target lifecycle cleanup removes the actor and its viewer binding.
            setActorVisible(actor, PhantomAwareness.shouldBeVisible(false));
        }
    }
    private static String key(String value){return value.toLowerCase(Locale.ROOT);}
}
