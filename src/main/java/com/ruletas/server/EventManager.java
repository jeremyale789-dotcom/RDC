package com.ruletas.server;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.ruletas.RuletasMod;
import com.ruletas.block.AshBlock;
import com.ruletas.block.ModBlocks;
import com.ruletas.net.FxPacket;
import com.ruletas.net.ModNet;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import com.ruletas.entity.ModEntities;
import com.ruletas.entity.NukeEntity;
import com.ruletas.entity.AshBodyEntity;
import com.ruletas.entity.MeteorEntity;
import com.ruletas.entity.SacBeamEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

import java.util.*;

/**
 * Eventos especiales. SOLO se pueden activar desde la ruleta 6 (RuletaServer pone {@link #authorized} mientras
 * ejecuta los comandos de esa ruleta):
 *   /evento sacrificio <jugador>  - 30 s: el jugador queda inmóvil lanzando rayos por los ojos y muere al final
 *   /evento meteoritos            - 10 min: todos van a una zona a 1000-2000 bloques de la cama de un jugador, con barrera y meteoritos
 *   /evento parar                 - (operadores) cancela el evento en curso
 */
@Mod.EventBusSubscriber(modid = RuletasMod.ID)
public final class EventManager {
    static boolean authorized;

    // ---- ajustes
    private static final int PREP = 60;                     // 3 s de preparación antes de empezar (el cliente carga el video y suena el audio al terminar)
    private static final int SAC_TICKS = 600;               // 30 s de evento, contados desde el fin de la preparación
    private static final int SAC_TAIL = 50;                 // 2,5 s más para ver el cuerpo de ceniza antes de devolver la cámara
    /** Golpes del audio (en ticks desde t=0): se aprovechan para soltar chispas y un destello de energía en el juego. */
    private static final int[] PULSES = {60, 120, 170, 230, 290, 350, 400, 460, 520};
    private static final int MET_TICKS = 12000;             // 10 min
    private static final double BORDER_SIZE = 1000;         // diámetro de la zona/barrera (1000 bloques)
    private static final double MIN_DIST = 1000, MAX_DIST = 2000;   // distancia de la zona a la cama de un jugador
    private static final double LOBBY_X = 0, LOBBY_Z = 0, LOBBY_MARGIN = 500;   // la zona nunca queda a menos de 500 bloques del lobby (0,0)
    private static final int BASE_CRATER = 18;              // radio del primer cráter (bloques)
    private static final int CRATER_STEP = 9;               // cuánto crece siempre (el 50 % de 18) ...
    private static final int STEP_MINUTES = 2;              // ... cada 2 minutos: 18, 27, 36, 45, 54
    private static final double SHOCK_R = 200;              // alcance de la onda expansiva (200 bloques)

    // ---- sacrificio
    private static int sacTick = -1;
    private static UUID sacId;
    private static Vec3 sacPos;
    private static float sacYaw;
    private static SacBeamEntity beam;
    private static boolean autoMeteors = true;     // false = los meteoritos solo caen cuando los pides con /evento meteorito

    // ---- meteoritos
    private record Saved(ResourceKey<Level> dim, double x, double y, double z, float yaw, float pitch) {}
    private static final class Meteor {
        Vec3 pos, vel;
        MeteorEntity ent;
    }
    private static int metTick = -1;
    private static double destX, destZ;
    private static final Map<UUID, Saved> SAVED = new HashMap<>();
    private static final List<Meteor> METEORS = new ArrayList<>();
    private static final List<Object[]> FAR = new ArrayList<>();   // {tick de impacto, posición}
    private static double oldCx, oldCz, oldSize;

    private EventManager() {}

    // =========================================================== comandos
    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("evento")
                .requires(s -> s.hasPermission(2))
                // /evento sacrificio <jugador> [x y z]  -> si das coordenadas, el elegido se teletransporta ahí antes de empezar
                .then(Commands.literal("sacrificio")
                        .then(Commands.argument("jugador", EntityArgument.player())
                                .executes(c -> {
                                    if (!authorized) return denied(c.getSource());
                                    return startSacrifice(c.getSource(), EntityArgument.getPlayer(c, "jugador"), null);
                                })
                                .then(Commands.argument("pos", Vec3Argument.vec3()).executes(c -> {
                                    if (!authorized) return denied(c.getSource());
                                    return startSacrifice(c.getSource(), EntityArgument.getPlayer(c, "jugador"), Vec3Argument.getVec3(c, "pos"));
                                }))))
                // /evento meteoritos [manual]  -> "manual": no caen solos, tú los llamas con /evento meteorito
                .then(Commands.literal("meteoritos")
                        .executes(c -> {
                            if (!authorized) return denied(c.getSource());
                            autoMeteors = true;
                            return startMeteors(c.getSource());
                        })
                        .then(Commands.literal("manual").executes(c -> {
                            if (!authorized) return denied(c.getSource());
                            autoMeteors = false;
                            return startMeteors(c.getSource());
                        })))
                // durante el evento (solo operadores): llamar un meteorito cuando quieras
                .then(Commands.literal("meteorito")
                        .executes(c -> callMeteor(c.getSource(), null, null))                                   // cerca de un jugador al azar
                        .then(Commands.literal("jugador").then(Commands.argument("objetivo", EntityArgument.player())
                                .executes(c -> callMeteor(c.getSource(), EntityArgument.getPlayer(c, "objetivo"), null))))
                        .then(Commands.argument("x", DoubleArgumentType.doubleArg()).then(Commands.argument("z", DoubleArgumentType.doubleArg())
                                .executes(c -> callMeteor(c.getSource(), null,
                                        new double[]{DoubleArgumentType.getDouble(c, "x"), DoubleArgumentType.getDouble(c, "z")})))))
                .then(Commands.literal("automatico").then(Commands.argument("activar", BoolArgumentType.bool()).executes(c -> {
                    autoMeteors = BoolArgumentType.getBool(c, "activar");
                    c.getSource().sendSuccess(() -> Component.literal("Meteoritos automáticos: " + (autoMeteors ? "sí" : "no")), false);
                    return 1;
                })))
                .then(Commands.literal("parar").executes(c -> {
                    stopAll(c.getSource().getServer());
                    return 1;
                })));
    }

    private static int denied(CommandSourceStack s) {
        s.sendFailure(Component.literal("Este evento solo se puede activar con la ruleta 6."));
        return 0;
    }

    private static void say(MinecraftServer server, String msg) {
        server.getPlayerList().broadcastSystemMessage(Component.literal(msg), false);
    }

    // =========================================================== sacrificio
    private static int startSacrifice(CommandSourceStack src, ServerPlayer target, Vec3 where) {
        MinecraftServer server = src.getServer();
        if (sacTick >= 0 || metTick >= 0) { src.sendFailure(Component.literal("Ya hay un evento en curso.")); return 0; }
        ServerLevel lvl = target.serverLevel();
        sacYaw = target.getYRot();
        if (where != null) {                                  // teletransporte previo a las coordenadas marcadas
            lvl.getChunk(((int) Math.floor(where.x)) >> 4, ((int) Math.floor(where.z)) >> 4);   // carga el chunk antes de llegar
            target.teleportTo(lvl, where.x, where.y, where.z, sacYaw, -85f);
            target.fallDistance = 0;
        }
        sacTick = 0;
        sacId = target.getUUID();
        sacPos = where != null ? where : target.position();
        // el cliente coloca la cámara fija a 7 bloques por delante del sacrificado
        ModNet.sendToAll(new FxPacket(5, 0, 0, sacId + "|" + sacPos.x + "|" + sacPos.y + "|" + sacPos.z + "|" + sacYaw));
        say(server, "§c§l" + target.getGameProfile().getName() + " se sacrificará para salvar el mundo...");

        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, PREP + SAC_TICKS + SAC_TAIL + 40, 255, false, false, false));
        target.setInvulnerable(true);

        // los demás jugadores se colocan en círculo alrededor, mirándolo (fuera de la línea de la cámara)
        List<ServerPlayer> others = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (p != target) others.add(p);
        for (int i = 0; i < others.size(); i++) {
            double a = Math.PI * 2 * i / Math.max(1, others.size()) + 0.7;
            double x = sacPos.x + Math.cos(a) * 11, z = sacPos.z + Math.sin(a) * 11;
            int y = surfaceY(lvl, (int) Math.floor(x), (int) Math.floor(z));
            float yaw = (float) Math.toDegrees(Math.atan2(-(sacPos.x - x), sacPos.z - z));
            others.get(i).teleportTo(lvl, x, y, z, yaw, 0f);
            others.get(i).fallDistance = 0;
        }
        return 1;
    }

    private static void tickSacrifice(MinecraftServer server) {
        if (sacTick < 0) return;
        ServerPlayer t = server.getPlayerList().getPlayer(sacId);
        if (t == null) { endSacrifice(server, null, false); return; }
        ServerLevel lvl = t.serverLevel();
        int k = sacTick++;
        int s = k - PREP;                                     // ticks de evento (s = 0 es cuando empieza el audio en los clientes)

        // inmóvil y mirando al cielo
        if (s < SAC_TICKS && (k % 5 == 0 || t.position().distanceToSqr(sacPos) > 0.25))
            t.connection.teleport(sacPos.x, sacPos.y, sacPos.z, sacYaw, -85f);

        if (s < SAC_TICKS) {
            // carga de energía (preparación y primeros segundos)
            if (s < 60) lvl.sendParticles(ParticleTypes.END_ROD, sacPos.x, sacPos.y + 1.0, sacPos.z, 6, 1.2, 1.2, 1.2, 0.06);

            // rayos por los ojos hacia el cielo: del segundo 2,0 al 29,0 del audio (los dibuja BeamRenderer, con latido en cada golpe)
            if (s == 40 && beam == null) {
                beam = ModEntities.SAC_BEAM.get().create(lvl);
                if (beam != null) {
                    beam.setPos(sacPos.x, sacPos.y, sacPos.z);
                    beam.setYRot(sacYaw);
                    lvl.addFreshEntity(beam);
                }
            }
        } else if (s == SAC_TICKS) {
            if (beam != null) { beam.discard(); beam = null; }
            killSacrificed(server, t);                         // la muerte llega justo cuando termina el audio (30 s)
        }

        if (s >= SAC_TICKS + SAC_TAIL) endSacrifice(server, null, false);
    }

    /** Muerte del sacrificado: queda su cuerpo de ceniza (que se deshace con los días) y un poco de ceniza en el suelo. */
    private static void killSacrificed(MinecraftServer server, ServerPlayer t) {
        ServerLevel lvl = t.serverLevel();
        t.setInvulnerable(false);
        t.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        AshBodyEntity body = ModEntities.ASH_BODY.get().create(lvl);
        if (body != null) {
            body.setPos(sacPos.x, sacPos.y, sacPos.z);
            body.setYRot(sacYaw);
            body.start(lvl.getDayTime());
            lvl.addFreshEntity(body);
        }
        ashPile(lvl, sacPos, RandomSourceHolder.rnd);
        sound(lvl, "ash_poof", sacPos.x, sacPos.y, sacPos.z, 3f, 1f);
        forced3(lvl, ParticleTypes.ASH, sacPos.x, sacPos.y + 1, sacPos.z, 160, 1.2, 1.2, 1.2, 0.05);
        forced3(lvl, ParticleTypes.LARGE_SMOKE, sacPos.x, sacPos.y + 1, sacPos.z, 40, 0.8, 1.0, 0.8, 0.02);
        t.hurt(t.damageSources().genericKill(), Float.MAX_VALUE);
        say(server, "§6§l" + t.getGameProfile().getName() + " se sacrificó para salvar el mundo.");
    }

    /** Fin del evento (o cancelación): devuelve la cámara a todos y suelta al jugador si seguía vivo. */
    private static void endSacrifice(MinecraftServer server, ServerPlayer t, boolean ignored) {
        if (beam != null) { beam.discard(); beam = null; }
        ModNet.sendToAll(new FxPacket(6, 0, 0, ""));
        ServerPlayer p = t != null ? t : (sacId == null ? null : server.getPlayerList().getPlayer(sacId));
        if (p != null) {
            p.setInvulnerable(false);
            p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        }
        sacTick = -1;
        sacId = null;
    }

    /** Una capa de ceniza de 3x3 bajo el cuerpo (el bloque se deshace solo con los días). */
    private static void ashPile(ServerLevel lvl, Vec3 pos, Random rnd) {
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            int x = (int) Math.floor(pos.x) + dx, z = (int) Math.floor(pos.z) + dz;
            if (!lvl.hasChunkAt(new BlockPos(x, (int) pos.y, z))) continue;
            BlockPos bp = new BlockPos(x, lvl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
            BlockState cur = lvl.getBlockState(bp);
            if ((cur.isAir() || cur.canBeReplaced()) && Block.canSupportCenter(lvl, bp.below(), Direction.UP))
                lvl.setBlock(bp, ModBlocks.CENIZA.get().defaultBlockState().setValue(AshBlock.AGE, rnd.nextInt(2)), 3);
        }
    }

    /**
     * Altura de la superficie en (x,z). IMPORTANTE: Level.getHeight devuelve el fondo del mundo si el chunk no está cargado
     * (así te caías al vacío al teletransportarte lejos), por eso primero se fuerza a cargar/generar el chunk.
     */
    private static int surfaceY(ServerLevel lvl, int x, int z) {
        lvl.getChunk(x >> 4, z >> 4);
        int y = lvl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        return y <= lvl.getMinBuildHeight() + 1 ? lvl.getSeaLevel() + 1 : y;
    }

    /** /evento meteorito ...: llama un meteorito ahora mismo (solo mientras hay lluvia de meteoritos). */
    private static int callMeteor(CommandSourceStack src, ServerPlayer near, double[] xz) {
        if (metTick < 0) { src.sendFailure(Component.literal("No hay una lluvia de meteoritos en curso.")); return 0; }
        ServerLevel lvl = src.getServer().overworld();
        Random rnd = RandomSourceHolder.rnd;
        double tx, tz;
        if (xz != null) { tx = xz[0]; tz = xz[1]; }
        else {
            ServerPlayer p = near;
            if (p == null) {
                List<ServerPlayer> ps = lvl.players();
                if (ps.isEmpty()) return 0;
                p = ps.get(rnd.nextInt(ps.size()));
            }
            tx = p.getX() + (rnd.nextDouble() - 0.5) * 60; tz = p.getZ() + (rnd.nextDouble() - 0.5) * 60;
        }
        launchMeteor(lvl, tx, tz, rnd, metTick);
        return 1;
    }

    /** Lanza un meteorito hacia (tx,tz): con caída visible si hay chunks cargados, y si no, solo sonido e impacto a los 3 s. */
    private static void launchMeteor(ServerLevel lvl, double tx, double tz, Random rnd, int k) {
        if (lvl.hasChunkAt(new BlockPos((int) tx, 64, (int) tz))) {
            spawnMeteor(lvl, new Vec3(tx, surfaceY(lvl, (int) tx, (int) tz), tz), rnd);
        } else {
            Vec3 far = new Vec3(tx, lvl.getSeaLevel(), tz);
            sound(lvl, "meteor_fly", far.x, far.y, far.z, 14f, 1f);
            FAR.add(new Object[]{k + 60, far});
        }
    }

    /** Silueta de una persona hecha de ceniza (vista desde arriba, ~7x10 bloques), orientada como miraba el jugador. */
    private static void ash(ServerLevel lvl, Vec3 pos, float yawDeg, Random rnd) {
        String[] shape = {"...X...", "..XXX..", "..XXX..", "XXXXXXX", "X.XXX.X", "X.XXX.X", "..XXX..", "..X.X..", "..X.X..", "..X.X.."};
        double y = Math.toRadians(yawDeg);
        double rx = Math.cos(y), rz = Math.sin(y), fx = -Math.sin(y), fz = Math.cos(y);
        for (int v = 0; v < shape.length; v++) {
            for (int u = 0; u < 7; u++) {
                if (shape[v].charAt(u) != 'X') continue;
                double lr = u - 3, lf = 4.0 - v;                       // la cabeza queda hacia donde miraba
                int x = (int) Math.floor(pos.x + rx * lr + fx * lf), z = (int) Math.floor(pos.z + rz * lr + fz * lf);
                if (!lvl.hasChunkAt(new BlockPos(x, (int) pos.y, z))) continue;
                BlockPos bp = new BlockPos(x, lvl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
                BlockState cur = lvl.getBlockState(bp);
                if ((cur.isAir() || cur.canBeReplaced()) && Block.canSupportCenter(lvl, bp.below(), Direction.UP))
                    lvl.setBlock(bp, ModBlocks.CENIZA.get().defaultBlockState().setValue(AshBlock.AGE, rnd.nextInt(2)), 3);
            }
        }
    }

    // =========================================================== meteoritos
    /** Minuto del evento (0 = primer minuto). */
    private static int minute() { return Math.max(0, metTick) / 1200; }

    /** Cuántas veces ha crecido ya el cráter (cada 2 minutos una vez). */
    private static int craterStep() { return minute() / STEP_MINUTES; }

    /** Radio del cráter ahora mismo: 18 + 9 por cada 2 minutos transcurridos. */
    private static int craterRadius() { return BASE_CRATER + CRATER_STEP * craterStep(); }

    /** Factor de tamaño de meteoritos y explosiones: igual de proporcional que el cráter (1, 1,5, 2, 2,5, 3). */
    private static float sizeFactor() { return craterRadius() / (float) BASE_CRATER; }

    /** Distancia del punto del cuadrado de la zona más cercano al lobby. */
    private static double zoneDistToLobby(double cx, double cz) {
        double h = BORDER_SIZE / 2;
        double px = Math.max(cx - h, Math.min(LOBBY_X, cx + h)), pz = Math.max(cz - h, Math.min(LOBBY_Z, cz + h));
        return Math.hypot(px - LOBBY_X, pz - LOBBY_Z);
    }

    private static int startMeteors(CommandSourceStack src) {
        MinecraftServer server = src.getServer();
        if (sacTick >= 0 || metTick >= 0) { src.sendFailure(Component.literal("Ya hay un evento en curso.")); return 0; }
        List<ServerPlayer> players = new ArrayList<>(server.getPlayerList().getPlayers());
        if (players.isEmpty()) return 0;
        ServerLevel over = server.overworld();
        Random rnd = RandomSourceHolder.rnd;
        rnd.setSeed(System.nanoTime());

        // cama de un jugador al azar (si no tiene, el spawn del mundo)
        ServerPlayer ref = players.get(rnd.nextInt(players.size()));
        BlockPos bed = ref.getRespawnPosition();
        if (bed == null) bed = over.getSharedSpawnPos();

        // destino: entre 1000 y 2000 bloques de esa cama, con toda la zona lejos del lobby, y sobre tierra firme
        double dx = Double.NaN, dz = Double.NaN, lastOk = 0;
        double fx = Double.NaN, fz = Double.NaN;
        for (int attempt = 0; attempt < 80; attempt++) {
            double ang = rnd.nextDouble() * Math.PI * 2, dist = MIN_DIST + rnd.nextDouble() * (MAX_DIST - MIN_DIST);
            double cx = Math.floor(bed.getX() + Math.cos(ang) * dist) + 0.5, cz = Math.floor(bed.getZ() + Math.sin(ang) * dist) + 0.5;
            if (zoneDistToLobby(cx, cz) < LOBBY_MARGIN) continue;
            fx = cx; fz = cz;                                                   // válido aunque sea agua (por si no hay otro)
            int y = surfaceY(over, (int) cx, (int) cz);
            BlockState below = over.getBlockState(new BlockPos((int) cx, y - 1, (int) cz));
            if (below.getFluidState().isEmpty() && !below.isAir()) { dx = cx; dz = cz; break; }
        }
        if (Double.isNaN(dx)) {
            if (!Double.isNaN(fx)) { dx = fx; dz = fz; }
            else {                                                              // cama pegada al lobby: la zona se pone lejos, en dirección contraria
                double ang = (bed.getX() == 0 && bed.getZ() == 0) ? rnd.nextDouble() * Math.PI * 2 : Math.atan2(bed.getZ() - LOBBY_Z, bed.getX() - LOBBY_X);
                double far = BORDER_SIZE / 2 + LOBBY_MARGIN + 100;
                dx = Math.floor(LOBBY_X + Math.cos(ang) * far) + 0.5; dz = Math.floor(LOBBY_Z + Math.sin(ang) * far) + 0.5;
            }
        }
        destX = dx; destZ = dz;

        // guarda dónde estaba cada jugador y los lleva al centro de la zona
        SAVED.clear();
        for (ServerPlayer p : players) {
            SAVED.put(p.getUUID(), new Saved(p.level().dimension(), p.getX(), p.getY(), p.getZ(), p.getYRot(), p.getXRot()));
            double ox = destX + (rnd.nextDouble() - 0.5) * 12, oz = destZ + (rnd.nextDouble() - 0.5) * 12;
            int oy = surfaceY(over, (int) ox, (int) oz);                       // chunk cargado antes: si no, caías al vacío
            p.teleportTo(over, ox, oy + 0.5, oz, p.getYRot(), 0f);
            p.fallDistance = 0;
        }

        // barrera: el borde del mundo
        WorldBorder b = over.getWorldBorder();
        oldCx = b.getCenterX(); oldCz = b.getCenterZ(); oldSize = b.getSize();
        b.setCenter(destX, destZ);
        b.setSize(BORDER_SIZE);

        metTick = 0;
        ModNet.sendToAll(new FxPacket(7, MET_TICKS, 0, ""));
        say(server, "§4§lLLUVIA DE METEORITOS§r§c: sobrevivan 10 minutos. No hay escapatoria.");
        return 1;
    }

    private static void tickMeteors(MinecraftServer server) {
        if (metTick < 0) return;
        ServerLevel lvl = server.overworld();
        Random rnd = RandomSourceHolder.rnd;
        int k = metTick++;
        double progress = k / (double) MET_TICKS;

        // aparecen meteoritos solos (enormes, así que no tan seguido): cada 6 s al principio, cada 3 s al final. Con "manual" no caen solos.
        int period = (int) (120 - 60 * progress);
        if (autoMeteors && k > 60 && k % Math.max(40, period) == 0) {
            int count = progress > 0.7 ? 2 : 1;
            List<ServerPlayer> ps = lvl.players();
            for (int i = 0; i < count; i++) {
                double tx, tz;
                if (!ps.isEmpty() && rnd.nextDouble() < 0.6) {           // cerca de un jugador
                    ServerPlayer p = ps.get(rnd.nextInt(ps.size()));
                    tx = p.getX() + (rnd.nextDouble() - 0.5) * 160; tz = p.getZ() + (rnd.nextDouble() - 0.5) * 160;
                } else {                                                   // en cualquier parte de los 1000 bloques
                    tx = destX + (rnd.nextDouble() - 0.5) * BORDER_SIZE * 0.95; tz = destZ + (rnd.nextDouble() - 0.5) * BORDER_SIZE * 0.95;
                }
                launchMeteor(lvl, tx, tz, rnd, k);
            }
        }

        // mueve los meteoritos
        Iterator<Meteor> it = METEORS.iterator();
        while (it.hasNext()) {
            Meteor m = it.next();
            Vec3 next = m.pos.add(m.vel);
            BlockHitResult hit = lvl.clip(new ClipContext(m.pos, next.add(m.vel.normalize().scale(3.5)),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, m.ent));
            if (hit.getType() != HitResult.Type.MISS || next.y < lvl.getMinBuildHeight()) {
                impact(lvl, hit.getType() != HitResult.Type.MISS ? hit.getLocation() : next, rnd, true);
                m.ent.discard();
                it.remove();
                continue;
            }
            m.pos = next;
            m.ent.setPos(next.x, next.y - 1.0, next.z);          // la entidad dibuja desde su base; su centro queda en next
            if (k % 8 == 0) lvl.playSound(null, next.x, next.y, next.z, SoundEvents.FIRECHARGE_USE, SoundSource.AMBIENT, 8f, 0.5f);
        }

        for (Iterator<Object[]> fi = FAR.iterator(); fi.hasNext(); ) {
            Object[] f = fi.next();
            if ((int) f[0] <= k) { impact(lvl, (Vec3) f[1], rnd, false); fi.remove(); }
        }
        tickNukes(rnd);

        // barrera: quien reaparece fuera de la zona vuelve a entrar
        if (k % 40 == 0) {
            for (ServerPlayer p : lvl.getServer().getPlayerList().getPlayers()) {
                if (!p.isAlive()) continue;
                if (p.level() != lvl || Math.abs(p.getX() - destX) > BORDER_SIZE / 2 + 3 || Math.abs(p.getZ() - destZ) > BORDER_SIZE / 2 + 3) {
                    int ox = (int) (destX + (rnd.nextDouble() - 0.5) * 12), oz = (int) (destZ + (rnd.nextDouble() - 0.5) * 12);
                    p.teleportTo(lvl, ox + 0.5, surfaceY(lvl, ox, oz) + 0.5, oz + 0.5, p.getYRot(), 0f);
                    p.fallDistance = 0;
                }
            }
        }

        // tiempo restante en la barra de acción
        if (k % 20 == 0) {
            int left = (MET_TICKS - k) / 20;
            Component c = Component.literal(String.format("§cMeteoritos: quedan %02d:%02d", left / 60, left % 60));
            for (ServerPlayer p : lvl.getServer().getPlayerList().getPlayers()) p.displayClientMessage(c, true);
        }
        if (k >= MET_TICKS) endMeteors(server, true);
    }

    private static void spawnMeteor(ServerLevel lvl, Vec3 target, Random rnd) {
        Vec3 vel = new Vec3((rnd.nextDouble() - 0.5) * 1.6, -(2.0 + rnd.nextDouble() * 0.8), (rnd.nextDouble() - 0.5) * 1.6);
        Vec3 start = target.subtract(vel.scale(60));
        BlockPos sp = BlockPos.containing(start);
        if (!lvl.hasChunkAt(sp)) { impact(lvl, target, rnd, true); return; }
        sound(lvl, "meteor_fly", target.x, target.y, target.z, 14f, 1f);     // crece durante 3 s y llega a su punto máximo justo al impactar
        MeteorEntity ent = ModEntities.METEOR.get().create(lvl);
        if (ent == null) return;
        // la rotación apunta en la dirección de vuelo (el renderizador dibuja la cola hacia el lado contrario)
        ent.setYRot((float) Math.toDegrees(Math.atan2(-vel.x, vel.z)));
        ent.setXRot((float) -Math.toDegrees(Math.atan2(vel.y, Math.hypot(vel.x, vel.z))));
        ent.setSize(sizeFactor());
        ent.setPos(start.x, start.y - 1.0, start.z);
        lvl.addFreshEntity(ent);
        Meteor m = new Meteor();
        m.pos = start; m.vel = vel; m.ent = ent;
        METEORS.add(m);
    }

    // ---- impacto tipo bomba nuclear: destello, cráter enorme, onda expansiva que daña toda el área y hongo de humo
    private static final class Nuke {
        ServerLevel lvl; Vec3 at; BlockPos c; int radius; int age; boolean carve;
        final Set<UUID> hit = new HashSet<>();
    }
    private static final List<Nuke> NUKES = new ArrayList<>();

    private static void impact(ServerLevel lvl, Vec3 at, Random rnd, boolean carve) {
        if (NUKES.size() >= 6) return;
        Nuke n = new Nuke();
        n.lvl = lvl; n.at = at; n.c = BlockPos.containing(at); n.radius = craterRadius(); n.carve = carve;
        NukeEntity vis = ModEntities.NUKE.get().create(lvl);          // la explosión que se ve (geometría 3D con texturas propias)
        if (vis != null) { vis.setSize(n.radius / (float) BASE_CRATER); vis.setPos(at.x, at.y, at.z); lvl.addFreshEntity(vis); }
        sound(lvl, "nuke_boom", at.x, at.y, at.z, 20f, 1f);
        NUKES.add(n);
    }

    private static void tickNukes(Random rnd) {
        Iterator<Nuke> it = NUKES.iterator();
        while (it.hasNext()) {
            Nuke n = it.next();
            int age = n.age++;
            int steps = Math.max(8, n.radius / 2);                  // cráteres grandes: más ticks para no congelar el servidor
            if (n.carve && age < steps) carve(n, age, steps);
            if (n.carve && age == steps) scorch(n, rnd);
            if (age == 10) sound(n.lvl, "nuke_boom", n.at.x, n.at.y, n.at.z, 8f, 0.7f);   // eco grave de la onda
            if (age < 50) shock(n, age);
            if (age >= 60 && age >= Math.max(8, n.radius / 2) + 5) it.remove();
        }
    }

    /** Cava el cráter por capas (de dentro hacia fuera) en 8 ticks para no congelar el servidor. Sin drops. */
    private static void carve(Nuke n, int step, int steps) {
        ServerLevel lvl = n.lvl;
        int R = n.radius;
        double lo = R * step / (double) steps, hi = R * (step + 1) / (double) steps;
        double lo2 = lo * lo, hi2 = hi * hi, R2 = (double) R * R, lining2 = (R - 1.5) * (R - 1.5);
        final double DEEP = 1.7;                                   // el cuenco es menos profundo que ancho (profundidad ~ R / 1,7)
        int depth = (int) (R / DEEP) + 1;
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
        int cy = n.c.getY() + (int) (R * 0.15);
        for (int dx = -R; dx <= R; dx++) for (int dz = -R; dz <= R; dz++) {
            int h2 = dx * dx + dz * dz;
            if (h2 > R2) continue;
            for (int dy = -depth; dy <= R; dy++) {
                double ys = dy < 0 ? dy * DEEP : dy;
                double d2 = h2 + ys * ys;
                if (d2 < lo2 || d2 >= hi2 || d2 > R2) continue;
                mp.set(n.c.getX() + dx, cy + dy, n.c.getZ() + dz);
                if (!lvl.hasChunkAt(mp)) continue;
                BlockState st = lvl.getBlockState(mp);
                if (st.isAir() || st.is(Blocks.BEDROCK)) continue;
                BlockState put = Blocks.AIR.defaultBlockState();
                if (d2 >= lining2 && dy < 0) {                      // forro del cráter: magma y obsidiana
                    int r = (dx * 31 + dz * 17 + dy * 7) & 7;
                    put = r < 3 ? Blocks.MAGMA_BLOCK.defaultBlockState() : (r < 5 ? Blocks.OBSIDIAN.defaultBlockState() : st);
                }
                lvl.setBlock(mp, put, 2 | 16);
            }
        }
    }

    private static void scorch(Nuke n, Random rnd) {
        ServerLevel lvl = n.lvl;
        for (int i = 0; i < 40 + n.radius * 3; i++) {
            double a = rnd.nextDouble() * Math.PI * 2, r = n.radius * 0.6 + rnd.nextDouble() * (n.radius + 14);
            int x = (int) (n.at.x + Math.cos(a) * r), z = (int) (n.at.z + Math.sin(a) * r);
            BlockPos probe = new BlockPos(x, n.c.getY(), z);
            if (!lvl.hasChunkAt(probe)) continue;
            int y = lvl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos fp = new BlockPos(x, y, z);
            if (lvl.getBlockState(fp).isAir() && !lvl.getBlockState(fp.below()).isAir() && lvl.getBlockState(fp.below()).getFluidState().isEmpty())
                lvl.setBlock(fp, Blocks.FIRE.defaultBlockState(), 3);
        }
    }

    /** Onda expansiva: un frente que avanza 4 bloques/tick hasta 200 bloques y daña, empuja y quema lo que alcanza (la ve NukeRenderer). */
    /** En los últimos 3 minutos (quedan 3, 2 y 1) cada impacto revienta un tótem sí o sí. */
    private static boolean finalPhase() { return metTick >= MET_TICKS - 3 * 1200; }
    private static final int GRACE_TICKS = 60;              // 3 s sin daño tras reventar un tótem (solo en la fase final)
    private static final Map<UUID, Integer> GRACE = new HashMap<>();

    private static int totems(LivingEntity e) {
        int n = 0;
        if (e.getMainHandItem().is(Items.TOTEM_OF_UNDYING)) n += e.getMainHandItem().getCount();
        if (e.getOffhandItem().is(Items.TOTEM_OF_UNDYING)) n += e.getOffhandItem().getCount();
        return n;
    }

    /**
     * Daño crudo mínimo para que, DESPUÉS de las reducciones de la víctima, quede al menos su vida + absorción + margen.
     * Se calcula con las fórmulas de Minecraft con los valores REALES de la víctima (armadura y dureza de sus atributos) y suponiendo
     * lo peor para nosotros en encantamientos (Protección contra explosiones IV en las 4 piezas = tope del 80 %) y su efecto de Resistencia.
     * Armadura: reducción = clamp(armadura - daño / (2 + dureza/4), armadura * 0.2, 20) / 25.
     * Con netherite completa (20 de armadura, 12 de dureza) eso da 80 % para daños pequeños y 16 % para daños altos; con Protección IV
     * el 80 % extra: hacen falta unos 215 de daño crudo para vencer 20 corazones + 16 de absorción, y 40 para una persona sin armadura.
     */
    private static double lethalRaw(LivingEntity e) {
        double armor = e.getAttributeValue(Attributes.ARMOR), tough = e.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
        double target = e.getHealth() + e.getAbsorptionAmount() + 6.0;
        MobEffectInstance r = e.getEffect(MobEffects.DAMAGE_RESISTANCE);
        double res = r == null ? 1.0 : Math.max(0.0, 1.0 - 0.2 * (r.getAmplifier() + 1));
        double ench = 0.8;                                     // peor caso: tope de protección por encantamientos
        double lo = 1, hi = 1.0e5;
        for (int i = 0; i < 60; i++) {
            double d = (lo + hi) / 2;
            double g = Math.max(armor * 0.2, Math.min(20.0, armor - d / (2 + tough / 4.0)));
            double fin = d * (1 - g / 25.0) * res * (1 - ench);
            if (fin >= target) hi = d; else lo = d;
        }
        return hi;
    }

    /**
     * Daño del frente de la onda:
     *  - minutos 10 a 4 (quedan más de 3): 2 de daño crudo en el primer minuto y +2 por cada minuto que pasa, algo menos con la distancia.
     *    Es un daño normal: la armadura y los encantamientos lo reducen como siempre.
     *  - últimos 3 minutos: el daño crudo exacto que supera vida + absorción + 6 tras las reducciones de la víctima ({@link #lethalRaw}),
     *    en todo el alcance: revienta un tótem sí o sí.
     */
    private static float damageFor(LivingEntity e, double dist) {
        if (finalPhase()) return (float) Math.min(lethalRaw(e), 1.0e6);
        double falloff = Math.max(0.0, 1 - dist / SHOCK_R);
        return (float) (2.0 * (minute() + 1) * (0.35 + 0.65 * falloff));
    }

    private static void shock(Nuke n, int age) {
        ServerLevel lvl = n.lvl;
        double r = (age + 1) * 4.0;
        AABB box = new AABB(n.at.x - r - 4, n.at.y - 80, n.at.z - r - 4, n.at.x + r + 4, n.at.y + 120, n.at.z + r + 4);
        for (LivingEntity e : lvl.getEntitiesOfClass(LivingEntity.class, box)) {
            if (n.hit.contains(e.getUUID())) continue;
            double dist = e.position().distanceTo(n.at);
            if (dist > r || dist > SHOCK_R) continue;
            n.hit.add(e.getUUID());
            if (finalPhase() && GRACE.getOrDefault(e.getUUID(), -1) > metTick) continue;       // 3 s de gracia tras reventar un tótem
            float dmg = damageFor(e, dist);
            int totemsBefore = totems(e);
            e.invulnerableTime = 0;
            e.hurt(lvl.damageSources().explosion(null, null), dmg);
            if (finalPhase() && totemsBefore > 0 && e.isAlive() && totems(e) < totemsBefore)    // se le reventó un tótem
                GRACE.put(e.getUUID(), metTick + GRACE_TICKS);
            Vec3 dir = e.position().subtract(n.at).normalize();
            e.push(dir.x * 1.8, 0.9, dir.z * 1.8);
            e.hurtMarked = true;
            if (dist < 60) e.setRemainingFireTicks(160);
        }
    }

    private static void endMeteors(MinecraftServer server, boolean announce) {
        ServerLevel over = server.overworld();
        for (Meteor m : METEORS) m.ent.discard();
        METEORS.clear();
        NUKES.clear();
        FAR.clear();
        GRACE.clear();
        WorldBorder b = over.getWorldBorder();
        b.setCenter(oldCx, oldCz);
        b.setSize(oldSize);
        for (Map.Entry<UUID, Saved> en : SAVED.entrySet()) {
            ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
            ServerLevel l = server.getLevel(en.getValue().dim());
            if (p == null || l == null) continue;
            Saved s = en.getValue();
            p.teleportTo(l, s.x(), s.y(), s.z(), s.yaw(), s.pitch());
        }
        SAVED.clear();
        metTick = -1;
        ModNet.sendToAll(new FxPacket(8, 0, 0, ""));
        if (announce) say(server, "§a§lLos meteoritos terminaron. ¡Sobrevivieron!");
    }

    // =========================================================== utilidades
    /** Partículas visibles a larga distancia (force) para todos los jugadores del nivel. */
    private static <T extends ParticleOptions> void forced(ServerLevel lvl, T opt, double x, double y, double z, int count, double spread, double speed) {
        for (ServerPlayer p : lvl.players()) lvl.sendParticles(p, opt, true, x, y, z, count, spread, spread, spread, speed);
    }

    private static <T extends ParticleOptions> void forced3(ServerLevel lvl, T opt, double x, double y, double z, int count, double dx, double dy, double dz, double speed) {
        for (ServerPlayer p : lvl.players()) lvl.sendParticles(p, opt, true, x, y, z, count, dx, dy, dz, speed);
    }

    /** Reproduce un sonido propio del mod (sounds.json) a todos los jugadores cercanos. Volumen > 1 = se oye más lejos (16 bloques por unidad). */
    private static void sound(ServerLevel lvl, String name, double x, double y, double z, float vol, float pitch) {
        SoundEvent ev = SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(RuletasMod.ID, name));
        lvl.playSound(null, x, y, z, ev, SoundSource.WEATHER, vol, pitch);
    }

    private static final class RandomSourceHolder { static final Random rnd = new Random(); }

    private static void stopAll(MinecraftServer server) {
        if (sacTick >= 0) endSacrifice(server, sacId == null ? null : server.getPlayerList().getPlayer(sacId), false);
        if (metTick >= 0) endMeteors(server, false);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        MinecraftServer server = e.getServer();
        tickSacrifice(server);
        tickMeteors(server);
    }

    /** Si el servidor se cierra durante los meteoritos, devuelve la barrera a su estado original (se guarda en el mundo). */
    @SubscribeEvent
    public static void onStopping(ServerStoppingEvent e) {
        if (metTick >= 0) endMeteors(e.getServer(), false);
    }
}
