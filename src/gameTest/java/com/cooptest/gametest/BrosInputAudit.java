package com.cooptest.gametest;

import com.cooptest.CoopMovesConfig;
import com.cooptest.PlayerCleanupHandler;
import com.cooptest.PoseNetworking;
import com.cooptest.bros.BrosHandler;
import com.cooptest.bros.BrosPayloads;
import com.cooptest.bros.client.BrosClientHandler;
import com.cooptest.client.ChargedDapClientHandler;
import com.cooptest.client.CoopAnimationHandler;
import com.cooptest.client.FirstPersonAnimationTest;
import com.cooptest.client.HighFiveClientHandler;
import com.cooptest.gametest.mixin.AuditBrosMouseAccessor;
import com.cooptest.platform.ClientAccess;
import com.cooptest.platform.ClientPlayNetworking;
import com.cooptest.platform.ClientTickEvents;
import com.cooptest.platform.KeyBindingHelper;
import com.cooptest.platform.PayloadTypeRegistry;
import com.cooptest.platform.ServerPlayNetworking;
import com.cooptest.platform.ServerTickEvents;
import com.google.gson.Gson;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/** Natural G/H/movement/Shift input, native mouse-turn callback and world-managed combat fixtures. */
public final class BrosInputAudit {
    private static final boolean HOST = "host".equals(System.getProperty("coopmoves.networkAudit"));
    private static final Set<UUID> ready = new HashSet<>(), acknowledged = new HashSet<>();
    private static final Set<String> movementSends = new HashSet<>();
    private static final List<String> abilitySends = new ArrayList<>();
    private static int phase, ticks, pending, clientTicks, pendingTicks, matchingTicks, targetId, armSends, endSends, fillingTicks, bunkerTicks;
    private static boolean listening, sentReady, pulsed, released, sawStart, sawEnd, sawFill, sawBunker, sawSprint, sawTurn;
    private static float expectedHealth, expectedShield;
    private static long releaseAt, lastAttackAt;
    private static BrosPayloads.State latest;
    private static String lastClip = "", lastState = "";
    private static double previousCx, previousCz, clientTravel, serverTravel, previousServerX, previousServerZ, peakSpeed;
    private static float firstHeading, shieldBeforeArrow;
    private static float priorHealthA, priorHealthB, priorShield;
    private static Zombie target, attacker;
    private static Arrow arrow;
    private static long localEndClock=-1,localEndDuration=-1;

    public static boolean enabled() { return Boolean.getBoolean("coopmoves.brosInputAudit"); }
    private static void record(String kind, Object value) { System.out.println("[Bros Input] " + kind + ": " + new Gson().toJson(value)); }
    private static List<KeyMapping> bindings(Minecraft client) {
        return List.of(ChargedDapClientHandler.getChargedDapKey(), HighFiveClientHandler.getHighFiveKey(), client.options.keyUp,
            client.options.keyDown, client.options.keyLeft, client.options.keyRight, client.options.keySprint, client.options.keyShift);
    }
    public static Boolean rawKeyOverride(int code) {
        if (!enabled() || Minecraft.getInstance().player == null) return null;
        for (var key : bindings(Minecraft.getInstance())) if (KeyBindingHelper.getBoundKeyOf(key).getValue() == code) return key.isDown();
        return null;
    }
    private static void keys(Minecraft client, boolean g, boolean h, boolean forward, boolean right, boolean back, boolean left, boolean sprint, boolean sneak) {
        ChargedDapClientHandler.getChargedDapKey().setDown(g); HighFiveClientHandler.getHighFiveKey().setDown(h);
        client.options.keyUp.setDown(forward); client.options.keyRight.setDown(right); client.options.keyDown.setDown(back);
        client.options.keyLeft.setDown(left); client.options.keySprint.setDown(sprint); client.options.keyShift.setDown(sneak);
    }
    private static void release(Minecraft client) { keys(client,false,false,false,false,false,false,false,false); releaseAt = 0; }
    public static void sent(CustomPacketPayload payload) {
        if (BrosShieldInputAudit.enabled()) { BrosShieldInputAudit.sent(payload); return; }
        if (!enabled()) return;
        if (payload instanceof BrosPayloads.Arm arm) { armSends++; record("Arm", Map.of("armed",arm.armed(),"phase",pending)); }
        else if (payload instanceof BrosPayloads.Ability ability) {
            abilitySends.add(ability.kind()+":"+ability.down()); record("Ability",Map.of("kind",ability.kind(),"down",ability.down(),"phase",pending));
        } else if (payload instanceof BrosPayloads.End) { endSends++; record("End",Map.of("phase",pending)); }
        else if (payload instanceof BrosPayloads.Input input) {
            if (input.forward() != 0) movementSends.add(input.forward() > 0 ? "forward" : "back");
            if (input.right() != 0) movementSends.add(input.right() > 0 ? "right" : "left");
            if (input.sprint()) { movementSends.add("sprint"); sawSprint = true; }
            if (input.turn() != 0) { movementSends.add("turn"); sawTurn = true; }
            String key = input.forward()+":"+input.right()+":"+input.sprint()+":"+(input.turn()!=0);
            if (!key.equals(lastState)) { lastState=key; record("Move input",input); }
        }
    }
    public static <T extends CustomPacketPayload> ClientPlayNetworking.PlayPayloadHandler<T> observeReceiver(
            CustomPacketPayload.Type<T> type, ClientPlayNetworking.PlayPayloadHandler<T> delegate) {
        if (BrosShieldInputAudit.enabled()) return BrosShieldInputAudit.observeReceiver(type,delegate);
        if (!enabled() || !type.equals(BrosPayloads.State.ID) && !type.equals(PoseNetworking.AnimStateSyncPayload.ID)) return delegate;
        return (packet,context) -> {
            delegate.receive(packet,context);
            context.client().execute(() -> {
                if(packet instanceof PoseNetworking.AnimStateSyncPayload animation) {
                    if(context.client().player!=null && animation.playerId().equals(context.client().player.getUUID())
                            && (animation.animStateOrdinal()==131 || animation.animStateOrdinal()==134)) {
                        var clock=((Map<?,?>)field(CoopAnimationHandler.class,"chargeStartTime")).get(animation.playerId());
                        localEndClock=clock instanceof Long value?value:-1;
                        record("End clock",Map.of("ordinal",animation.animStateOrdinal(),"clock",localEndClock));
                    }
                    return;
                }
                var state = (BrosPayloads.State)packet;
                if (latest != null && state.phase() != 0) clientTravel += Math.hypot(state.cx()-previousCx,state.cz()-previousCz);
                if (latest == null || latest.phase()!=state.phase() || latest.hud()!=state.hud()) record("State",state);
                latest=state; previousCx=state.cx(); previousCz=state.cz();
                sawFill |= (state.hud() & BrosPayloads.HUD_FILLING)!=0;
                sawBunker |= (state.hud() & BrosPayloads.HUD_BUNKER)!=0;
            });
        };
    }
    public static void damage(LivingEntity entity, DamageSource source, float amount, Boolean result) {
        if (BrosShieldInputAudit.enabled()) { BrosShieldInputAudit.damage(entity,source,amount,result); return; }
        if (!enabled() || !(entity instanceof ServerPlayer) && entity != target) return;
        record(result==null ? "Damage before" : "Damage after",Map.of("phase",phase,"entity",entity.getName().getString(),
            "amount",amount,"health",entity.getHealth(),"source",source.getMsgId(),"accepted",result==null ? "pending" : result.toString()));
    }
    public static void init() {
        if (BrosShieldInputAudit.enabled()) { BrosShieldInputAudit.init(); return; }
        PayloadTypeRegistry.playS2C().register(Request.TYPE,Request.CODEC);
        PayloadTypeRegistry.playC2S().register(Reply.TYPE,Reply.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(Request.TYPE,(packet,context)->context.client().execute(()->{
            if (packet.phase==12) {
                release(context.client()); System.out.println("[Bros Input] COMPLETE on "+(HOST?"host":"guest")); context.client().stop();
            } else {
                pending=packet.phase; targetId=packet.target; expectedHealth=packet.health; expectedShield=packet.shield;
                pendingTicks=matchingTicks=0; pulsed=released=false;
            }
        }));
        ServerPlayNetworking.registerGlobalReceiver(Reply.TYPE,(packet,context)->{
            if (!packet.success) throw new AssertionError("Bros client "+context.player().getName().getString()+": "+packet.detail);
            if (packet.phase==0) ready.add(context.player().getUUID());
            else if (packet.phase==phase) {
                acknowledged.add(context.player().getUUID());
                System.out.println("[Bros Input] Verified phase "+phase+" on "+context.player().getName().getString()+": "+packet.detail);
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(BrosInputAudit::client);
        if (HOST) ServerTickEvents.END_SERVER_TICK.register(BrosInputAudit::server);
    }
    private static void client(Minecraft client) {
        client.options.pauseOnLostFocus=false;
        if (++clientTicks>3600) throw new AssertionError("Bros client timed out at "+pending);
        if (client.player==null || client.level==null) return;
        if (HOST && !listening && client.getSingleplayerServer()!=null) {
            listening=true; client.getSingleplayerServer().execute(()->{
                try {
                    var server=client.getSingleplayerServer(); server.setUsesAuthentication(false);
                    server.getConnection().startTcpServerListener(InetAddress.getByName("127.0.0.1"),Integer.getInteger("coopmoves.networkAuditPort",25579));
                    System.out.println("[Bros Input] Listening on loopback");
                } catch (java.io.IOException exception) { throw new IllegalStateException(exception); }
            });
        }
        if (!sentReady) { sentReady=true; ClientPlayNetworking.send(new Reply(0,true,"ready")); }
        if (releaseAt!=0 && System.currentTimeMillis()>=releaseAt) release(client);
        var actors=client.level.players().stream().filter(p->Set.of("AuditHost","AuditGuest").contains(p.getName().getString())).toList();
        var clips=actors.stream().map(p->StrongSlapInputNetworkAudit.animation(client,p.getUUID())).toList();
        var clipSet=new HashSet<>(clips);
        sawStart |= clipSet.equals(Set.of("bros_start","bros_start_mirror"));
        sawEnd |= clipSet.equals(Set.of("bros_end","bros_end_mirror"));
        String clip=clips+":"+FirstPersonAnimationTest.isActive()+":"+BrosClientHandler.isEngaged();
        if (!clip.equals(lastClip)) { lastClip=clip; record("Visual",Map.of("phase",pending,"pal",clips,"firstPerson",FirstPersonAnimationTest.isActive(),"engaged",BrosClientHandler.isEngaged())); }
        if (pending==0) return;
        pendingTicks++;
        if (pending==1) {
            if (!pulsed) { keys(client,true,true,false,false,false,false,false,false); pulsed=true; }
            if (BrosClientHandler.isEngaged() && !released) { release(client); released=true; }
        } else if (pending==2) {
            int t=pendingTicks;
            keys(client,false,false,t<=12 || t>=81 && t<=92,t>=21 && t<=32,t>=41 && t<=52,t>=61 && t<=72,t>=81 && t<=92,false);
            if (t>=101 && t<=110) {
                var mouse=(AuditBrosMouseAccessor)client.mouseHandler;
                mouse.coopmoves$setAccumulatedDX(20); mouse.coopmoves$turnPlayer(.05);
                record("Mouse input",Map.of("phase",pending,"dx",20,"tick",t));
            }
        } else if (!pulsed && (pending==3 || pending==4)) {
            keys(client,pending==3,pending==4,false,false,false,false,false,false); pulsed=true; releaseAt=System.currentTimeMillis()+100;
        } else if (pending==5) {
            if (!pulsed) { keys(client,true,false,false,false,false,false,false,false); pulsed=true; }
            if (sawFill && latest!=null && latest.shield()>=.9999 && !released) { release(client); released=true; }
        } else if (pending==6 && !pulsed) {
            keys(client,false,true,false,false,false,false,false,false); pulsed=true;
        } else if (pending==8 && !pulsed) { release(client); pulsed=true; }
        else if (pending==11 && !pulsed) {
            keys(client,false,false,false,false,false,false,false,HOST); pulsed=true; releaseAt=System.currentTimeMillis()+150;
        }
        boolean engaged=BrosClientHandler.isEngaged(), fp=FirstPersonAnimationTest.isActive();
        if(localEndClock>=0 && localEndDuration<0 && !fp && CoopAnimationHandler.getAnimState(client.player.getUUID())==CoopAnimationHandler.AnimState.NONE) {
            localEndDuration=client.level.getGameTime()-localEndClock;
            record("End retired",Map.of("ticks",localEndDuration,"firstPerson",fp));
        }
        boolean idle=actors.size()==2 && clipSet.equals(Set.of("bros_idle","bros_idle_mirror")) && engaged && fp;
        boolean bunker=latest!=null && (latest.hud()&BrosPayloads.HUD_BUNKER)!=0;
        boolean filling=latest!=null && (latest.hud()&BrosPayloads.HUD_FILLING)!=0;
        var victim=client.level.getEntity(targetId) instanceof LivingEntity living ? living : null;
        boolean matched=switch(pending) {
            case -2 -> client.level.getBlockState(new BlockPos(0,80,0)).is(Blocks.GRASS_BLOCK);
            case -1 -> actors.size()==2 && client.player.onGround() && clips.stream().allMatch(String::isEmpty) && !engaged && !fp && client.player.getHealth()==20;
            case 1 -> idle && released && sawStart && latest!=null && latest.phase()==2;
            case 2 -> idle && pendingTicks>=126 && clientTravel>5 && movementSends.containsAll(Set.of("forward","right","back","left","sprint","turn"))
                && latest!=null && Math.hypot(latest.vx(),latest.vz())<.02 && Math.abs(latest.turnRate())<.1;
            case 3 -> idle && releaseAt==0 && latest!=null && latest.rushCd()>0 && Math.abs(latest.shield()*latest.shieldMax()-34)<.02
                && victim!=null && victim.getMaxHealth()==100 && victim.getHealth()<99;
            case 4 -> idle && releaseAt==0 && latest!=null && latest.pulseCd()>0 && Math.abs(latest.shield()*latest.shieldMax()-26)<.02
                && victim!=null && victim.getMaxHealth()==100 && victim.getHealth()<99;
            case 5 -> idle && sawFill && released && !filling && latest!=null && latest.shield()>=.9999;
            case 6 -> idle && sawBunker && bunker && pendingTicks>=14;
            case 7 -> idle && bunker && close(client.player.getHealth(),expectedHealth);
            case 8 -> idle && !bunker && !filling && latest!=null && latest.pulseCd()==0;
            case 9 -> idle && !bunker && close(client.player.getHealth(),expectedHealth);
            case 10 -> idle && !bunker && latest!=null && Math.abs(latest.shield()*latest.shieldMax()-expectedShield)<.03
                && close(client.player.getHealth(),expectedHealth);
            case 11 -> actors.size()==2 && !engaged && sawEnd && !fp && clips.stream().allMatch(String::isEmpty)
                && actors.stream().allMatch(p->CoopAnimationHandler.getAnimState(p.getUUID())==CoopAnimationHandler.AnimState.NONE)
                && localEndDuration>=10 && localEndDuration<=14 && client.player.onGround() && ClientAccess.screen(client)==null && close(client.player.getHealth(),expectedHealth);
            default -> throw new AssertionError(pending);
        };
        matchingTicks=matched?matchingTicks+1:0;
        if (matchingTicks>=4 || pendingTicks>500) {
            boolean inputChecked=matched && (pending==1 || pending==11);
            if (inputChecked) {
                client.options.keyUp.setDown(true); client.player.input.tick(); boolean moves=client.player.input.keyPresses.forward();
                client.options.keyUp.setDown(false); client.player.input.tick();
                if (moves==(pending==1)) throw new AssertionError("Bros movement lock did not match engagement");
            }
            String detail="engaged="+engaged+", pal="+clips+", firstPerson="+fp+", health="+client.player.getHealth()+", expectedHealth="+expectedHealth
                +", shield="+(latest==null?-1:latest.shield()*latest.shieldMax())+", bunker="+bunker+", filling="+filling
                +", travel="+clientTravel+", start="+sawStart+", end="+sawEnd+", movement="+movementSends+", abilities="+abilitySends
                +", ground="+client.player.onGround()+", observedTicks="+matchingTicks+", inputChecked="+inputChecked+", endDuration="+localEndDuration;
            ClientPlayNetworking.send(new Reply(pending,matched,detail)); pending=0;
            if (!matched) throw new AssertionError(detail);
        }
    }
    private static void server(MinecraftServer server) {
        if (++ticks>3600) throw new AssertionError("Bros server timed out at "+phase);
        var a=server.getPlayerList().getPlayerByName("AuditHost"); var b=server.getPlayerList().getPlayerByName("AuditGuest");
        if (a==null || b==null || !ready.containsAll(List.of(a.getUUID(),b.getUUID()))) return;
        Object session=((Map<?,?>)field(BrosHandler.class,"byEntity")).get(a.getUUID());
        if (session!=null) {
            double x=number(session,"cx"),z=number(session,"cz");
            if (phase==2) {
                serverTravel+=Math.hypot(x-previousServerX,z-previousServerZ);
                peakSpeed=Math.max(peakSpeed,Math.hypot(number(session,"vx"),number(session,"vz")));
            }
            previousServerX=x; previousServerZ=z;
            if (phase==5 && bool(session,"filling")) {
                fillingTicks++;
                record("Recharge tick",Map.of("index",fillingTicks,"shield",number(session,"shieldHp"),"hostHealth",a.getHealth(),"guestHealth",b.getHealth()));
                if (fillingTicks>1 && (!close((float)number(session,"shieldHp")-priorShield,.5F)
                    || !close(priorHealthA-a.getHealth(),.05F) || !close(priorHealthB-b.getHealth(),.05F))) throw new AssertionError("Native recharge gain/health cost differs");
                priorShield=(float)number(session,"shieldHp"); priorHealthA=a.getHealth(); priorHealthB=b.getHealth();
            }
            if (bool(session,"bunkering")) bunkerTicks++;
        }
        if (phase==0) {
            server.setDifficulty(Difficulty.NORMAL,true);
            var config=CoopMovesConfig.get();
            if (!config.noGriefMode || config.brosShieldHp!=40 || config.brosRushShieldCost!=6 || config.brosPulseShieldCost!=8
                || config.brosRechargeFullTicks!=80 || config.brosRechargeHealthCost!=.2F || config.brosBunkerDrain!=.06F
                || config.brosPulseCooldownTicks!=160) throw new AssertionError("Unexpected Bros configuration fixture");
            for(int x=-16;x<=48;x++) for(int z=-16;z<=48;z++) a.level().setBlock(new BlockPos(x,80,z),Blocks.GRASS_BLOCK.defaultBlockState(),3);
            for(var p:List.of(a,b)) {
                PlayerCleanupHandler.cleanup(p); p.setGameMode(GameType.SURVIVAL); com.cooptest.platform.EntityActions.invulnerable(p,false);
                p.removeAllEffects(); p.setHealth(20); p.setAbsorptionAmount(0); p.getFoodData().setFoodLevel(16); p.getFoodData().setSaturation(0);
                p.getInventory().clearContent(); for(var slot:List.of(EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET)) p.setItemSlot(slot,ItemStack.EMPTY);
                p.setDeltaMovement(0,0,0);
            }
            position(a,b); expect(server,-2);
        } else if (acknowledged.size()==2) {
            switch(phase) {
                case -2 -> { position(a,b); expect(server,-1); }
                case -1 -> expect(server,1);
                case 1 -> {
                    if (session==null || (byte)value(session,"phase")!=2 || !close((float)number(session,"shieldHp"),40)) throw new AssertionError("Bros did not enter through native arming");
                    firstHeading=(float)number(session,"heading"); expect(server,2);
                }
                case 2 -> {
                    if (session==null || serverTravel<5 || peakSpeed<.19 || Math.abs(number(session,"heading")-firstHeading)<2) throw new AssertionError("Bros did not move/sprint/turn cooperatively");
                    record("Movement",Map.of("travel",serverTravel,"peakSpeed",peakSpeed,"headingBefore",firstHeading,"headingAfter",number(session,"heading")));
                    target=spawn(a,session,"Rush",3,100); expect(server,3);
                }
                case 3 -> {
                    if (session==null || target.getHealth()>=99 || !close((float)number(session,"shieldHp"),34)) throw new AssertionError("Native Rush impact/cost missing");
                    if (number(session,"rushTicksLeft")>0) return;
                    record("Rush",Map.of("targetHealth",target.getHealth(),"shield",number(session,"shieldHp"),"cooldown",number(session,"rushCdUntil")-number(session,"ticks")));
                    target.discard(); target=spawn(a,session,"Pulse",3,100); expect(server,4);
                }
                case 4 -> {
                    if (session==null || target.getHealth()>=99 || !close((float)number(session,"shieldHp"),26)) throw new AssertionError("Native Pulse impact/cost missing");
                    record("Pulse",Map.of("targetHealth",target.getHealth(),"shield",number(session,"shieldHp"),"cooldown",number(session,"pulseCdUntil")-number(session,"ticks")));
                    target.discard(); target=null; expect(server,5);
                }
                case 5 -> {
                    if (session==null || fillingTicks<20 || !close((float)number(session,"shieldHp"),40)) throw new AssertionError("Native shield recharge missing");
                    if (number(session,"ticks")<number(session,"pulseCdUntil")) return;
                    attacker=spawn(a,session,"Attacker",2,20); attacker.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(4); expect(server,6);
                }
                case 6 -> {
                    if (session==null || !bool(session,"bunkering")) throw new AssertionError("Bunker did not activate/drain");
                    double distance=Math.hypot(attacker.getX()-number(session,"cx"),attacker.getZ()-number(session,"cz"));
                    if (bunkerTicks<10 || distance<2.05) return;
                    float shield=(float)number(session,"shieldHp"); attack(a); checkHealth(a,b,19.84F);
                    record("Bunker hit",Map.of("shieldBefore",shield,"shieldAfter",number(session,"shieldHp"),"hostHealth",a.getHealth(),"guestHealth",b.getHealth()));
                    if (!close(shield-(float)number(session,"shieldHp"),3.68F)) throw new AssertionError("Bunker shield damage differs");
                    expect(server,7);
                }
                case 7 -> expect(server,8);
                case 8 -> {
                    if (session==null || bool(session,"bunkering")) throw new AssertionError("Bunker release did not retire mode");
                    if (System.currentTimeMillis()-lastAttackAt<1300) return;
                    float shield=(float)number(session,"shieldHp"); attack(a); checkHealth(a,b,18.54F);
                    record("Normal hit",Map.of("shieldBefore",shield,"shieldAfter",number(session,"shieldHp"),"hostHealth",a.getHealth(),"guestHealth",b.getHealth()));
                    if (!close(shield-(float)number(session,"shieldHp"),1.4F)) throw new AssertionError("Normal shield damage differs");
                    expect(server,9);
                }
                case 9 -> {
                    shieldBeforeArrow=(float)number(session,"shieldHp");
                    arrow=new Arrow(a.level(),number(session,"cx")+5,82.1,number(session,"cz"),new ItemStack(Items.ARROW),new ItemStack(Items.BOW));
                    arrow.setOwner(attacker); arrow.setBaseDamage(2); arrow.setDeltaMovement(-1,0,0);
                    if(!a.level().addFreshEntity(arrow)) throw new AssertionError("Arrow fixture was not world-managed");
                    record("Arrow",Map.of("id",arrow.getId(),"uuid",arrow.getUUID().toString(),"shieldBefore",shieldBeforeArrow)); expect(server,10);
                }
                case 10 -> {
                    if (session==null || arrow==null || !arrow.isRemoved() || !close((float)number(session,"shieldHp"),shieldBeforeArrow-2)) throw new AssertionError("World-ticked arrow was not intercepted");
                    checkHealth(a,b,18.54F); record("Arrow intercepted",Map.of("shield",number(session,"shieldHp"),"reason",arrow.getRemovalReason().toString()));
                    attacker.discard(); expect(server,11);
                }
                case 11 -> {
                    if (BrosHandler.isEngaged(a.getUUID()) || BrosHandler.isEngaged(b.getUUID())) throw new AssertionError("Bros ownership leaked after Shift exit");
                    checkHealth(a,b,18.54F);
                    record("PASS",Map.of("fillingTicks",fillingTicks,"bunkerTicks",bunkerTicks,"travel",serverTravel,"peakSpeed",peakSpeed,"hostHealth",a.getHealth(),"guestHealth",b.getHealth()));
                    expect(server,12);
                }
                default -> throw new AssertionError(phase);
            }
        }
    }
    private static Zombie spawn(ServerPlayer player,Object session,String label,double distance,float health) {
        double[] direction=BrosHandler.forward((float)number(session,"heading"));
        Zombie mob=new Zombie(player.level()); mob.setPersistenceRequired(); mob.setSilent(true);
        ((GoalSelector)get(mob,Mob.class,"goalSelector")).removeAllGoals(goal->true);
        ((GoalSelector)get(mob,Mob.class,"targetSelector")).removeAllGoals(goal->true);
        mob.setCustomName(Component.literal("Bros "+label)); mob.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health); mob.setHealth(health);
        mob.setPos(number(session,"cx")+direction[0]*distance,81,number(session,"cz")+direction[1]*distance);
        if(!player.level().addFreshEntity(mob)) throw new AssertionError("Bros NPC fixture was not world-managed");
        record("Spawn",Map.of("label",label,"id",mob.getId(),"health",mob.getHealth(),"position",mob.position().toString(),"goalsCleared",true,"noAi",mob.isNoAi())); return mob;
    }
    private static void attack(ServerPlayer player) {
        attacker.setPos(player.getX(),player.getY(),player.getZ()+1.5); attacker.setDeltaMovement(0,0,0);
        record("Native attack",Map.of("phase",phase,"accepted",attacker.doHurtTarget(player.level(),player)));
        lastAttackAt=System.currentTimeMillis();
    }
    private static void checkHealth(ServerPlayer a,ServerPlayer b,float expected) {
        if(!close(a.getHealth(),expected)||!close(b.getHealth(),expected)) throw new AssertionError("Bros health differs: "+a.getHealth()+"/"+b.getHealth()+" expected "+expected);
    }
    private static boolean close(float a,float b) { return Math.abs(a-b)<.003F; }
    private static Object field(Class<?> type,String name) { return get(null,type,name); }
    private static Object value(Object object,String name) { return get(object,object.getClass(),name); }
    private static double number(Object object,String name) { return ((Number)value(object,name)).doubleValue(); }
    private static boolean bool(Object object,String name) { return (boolean)value(object,name); }
    private static Object get(Object object,Class<?> type,String name) {
        try { var field=type.getDeclaredField(name); field.setAccessible(true); return field.get(object); }
        catch(ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
    }
    private static void position(ServerPlayer a,ServerPlayer b) { a.connection.teleport(.5,81,.5,0,0); b.connection.teleport(1.9,81,.5,0,0); }
    private static void expect(MinecraftServer server,int next) {
        phase=next; acknowledged.clear();
        for(var p:server.getPlayerList().getPlayers()) ServerPlayNetworking.send(p,new Request(next,target==null?-1:target.getId(),p.getHealth(),next==10?shieldBeforeArrow-2:0));
    }
    public record Request(int phase,int target,float health,float shield) implements CustomPacketPayload {
        static final Type<Request> TYPE=new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests","bros_input_request"));
        static final StreamCodec<FriendlyByteBuf,Request> CODEC=StreamCodec.ofMember((p,b)->{b.writeVarInt(p.phase);b.writeInt(p.target);b.writeFloat(p.health);b.writeFloat(p.shield);},b->new Request(b.readVarInt(),b.readInt(),b.readFloat(),b.readFloat()));
        @Override public Type<Request> type(){return TYPE;}
    }
    public record Reply(int phase,boolean success,String detail) implements CustomPacketPayload {
        static final Type<Reply> TYPE=new Type<>(Identifier.fromNamespaceAndPath("coopmoves_tests","bros_input_reply"));
        static final StreamCodec<FriendlyByteBuf,Reply> CODEC=StreamCodec.ofMember((p,b)->{b.writeVarInt(p.phase);b.writeBoolean(p.success);b.writeUtf(p.detail);},b->new Reply(b.readVarInt(),b.readBoolean(),b.readUtf()));
        @Override public Type<Reply> type(){return TYPE;}
    }
    private BrosInputAudit(){}
}
