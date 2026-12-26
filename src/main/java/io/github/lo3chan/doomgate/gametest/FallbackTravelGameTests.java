package io.github.lo3chan.doomgate.gametest;

import io.github.lo3chan.doomgate.DoomgateConfig;
import io.github.lo3chan.doomgate.block.ChevronBlock;
import io.github.lo3chan.doomgate.block.GateBlock;
import io.github.lo3chan.doomgate.blockentity.GateBlockEntity;
import io.github.lo3chan.doomgate.geometry.GateGeometry;
import io.github.lo3chan.doomgate.geometry.GateGeometry.Offset;
import io.github.lo3chan.doomgate.init.ModBlocks;
import io.github.lo3chan.doomgate.multiblock.GateDetector;
import io.github.lo3chan.doomgate.network.BridgeMode;
import io.github.lo3chan.doomgate.network.DoomgateSavedData.ConnectionRecord;
import io.github.lo3chan.doomgate.stargate.ConnectionManager;
import io.github.lo3chan.doomgate.stargate.GateAddressing;
import io.github.lo3chan.doomgate.stargate.GateState;
import io.github.lo3chan.doomgate.travel.Facing4;
import io.github.lo3chan.doomgate.travel.FrameRotation;
import java.lang.reflect.Field;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Headless GameTests for Wave-6b fallback transport (SPEC §9): swept crossing,
 * velocity/yaw transform (NORTH -> EAST), 20-tick cooldown anti-ping-pong,
 * ItemEntity crossing, and aperture-boundary rejection.
 *
 * <p>Rings are built block-by-block like {@link GateLifecycleGameTests}, using
 * {@link GateGeometry#worldDelta} so perpendicular facings work. Centre bands
 * sit on a ladder at 233..360 (12 apart within a pair, 11 between pairs;
 * tests 7-9 time-share the 233/245, 256/268 and 279/291 pairs with late
 * ring placement — centre Y above ~371 is unbuildable at origin Y=-60
 * because the ring top would exceed build height 319 —
 * cross-instance neighbours are 8 apart in X, so 11 in Y cannot overwrite a
 * NORTH ring's cells), clear of every other suite's bands
 * (RingGameTests 8/25, GateLifecycleGameTests up to 144, DialerGameTests
 * 160..220 — GameTest instances sit 8 blocks apart in X while a ring spans
 * 11, so overlapping bands in neighbouring instances overwrite each other;
 * an earlier 161-based ladder collided with the Dialer suite's 160 band and
 * failed ring formation). Dial steps are staggered per test (idle 60 + 15k
 * ticks) so this suite's connection records are never alive during the
 * other suites' early global-empty checks (persistence cleanup, dialer
 * unknown-address assert, both at ~tick 0-41).
 *
 * <p>Entities are placed by scripted one-tick moves: placed 2 blocks
 * front/back of the plane, idled 2 ticks so the teleporter's Post-tick
 * prev-position seeding runs in that frame, then placed across the plane
 * and idled so a Post scan sees exactly one crossing segment. The proxy
 * entity is a no-gravity, no-free-will pig.
 *
 * <p><b>Player-case substitution (evidence-backed):</b> the two
 * player-named tests below run the pig proxy, because a mock
 * {@code ServerPlayer} is infeasible on this dev runtime with Immersive
 * Portals present: (1) {@code makeMockServerPlayerInLevel()} crashes the
 * server tick loop in IP's {@code placeNewPlayer} connection-established
 * mixin sending payload {@code imm_ptl:dim_int_id_sync}
 * (crash-2026-12-26_14.14.14); (2) constructing the player manually and
 * adding it via {@code ServerLevel.addNewPlayer} (bypassing PlayerList)
 * crashes in IP's EntitySync tick sending redirected payload {@code i:r}
 * (crash-2026-12-26_14.16.43). The {@code ServerPlayer.teleportTo}
 * overload branch in the teleporter is therefore manual-test-only; it
 * shares the entire sweep/cooldown/anti-suffocation path with the generic
 * branch these tests exercise.
 *
 * <p><b>IP-mode workaround (test-only):</b> the dev runtime HAS Immersive
 * Portals, so {@code tryBeginDial}'s bridge choice would pick
 * {@link BridgeMode#IP} and the fallback teleporter would (correctly) skip
 * the connection. The dial helper therefore flips the post-load
 * {@code ipBridgeEnabled} server-config holder to false for the single
 * synchronous dial call (config reads are cached, and {@code set()} without
 * {@code save()} never writes the file), then restores it immediately; the
 * choice is immutable on both BEs + the connection record after that call.
 * If a future config change defeated that, a reflective fallback forces
 * {@code bridgeMode=FALLBACK} on both BEs and rewrites the connection record
 * (test-only hack; Wave 7 covers real IP mode). {@code fallbackTeleportEnabled}
 * is likewise forced true for the test run (its file default is already true).
 */
@GameTestHolder("doomgate")
@PrefixGameTestTemplate(false)
public final class FallbackTravelGameTests {

    private FallbackTravelGameTests() {
    }

    /**
     * (1) Front crossing exits the peer's front side.
     * Named for the SPEC player case; runs the pig proxy (see class javadoc).
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void fallbackPlayerCrossesFront(GameTestHelper helper) {
        BlockPos centerA = new BlockPos(0, 233, 0);
        BlockPos centerB = new BlockPos(0, 245, 0);
        placeRing(helper, centerA, Direction.NORTH);
        placeRing(helper, centerB, Direction.NORTH);
        Entity[] pigRef = new Entity[1];

        helper.startSequence()
                .thenIdle(60)
                .thenExecute(() -> {
                    assertFormed(helper, centerA, centerB);
                    beginDialFallback(helper, centerA, centerB);
                })
                .thenIdle(GateState.KAWOOSH_TICKS + 8)
                .thenExecute(() -> {
                    assertOpenFallback(helper, centerA, centerB);
                    pigRef[0] = spawnPig(helper, frontOf(centerA, Direction.NORTH));
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    Entity pig = pigRef[0];
                    assertNearRel(helper, pig, frontOf(centerA, Direction.NORTH), 2.0,
                            "pig should still be at A's front before crossing");
                    moveToRel(helper, pig, backOf(centerA, Direction.NORTH));
                    pig.setDeltaMovement(0.0, 0.0, 0.6);
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    Entity pig = pigRef[0];
                    assertNearRel(helper, pig, frontExitOf(centerB, Direction.NORTH), 2.5,
                            "pig should exit B's front side after front crossing");
                    pig.discard();
                    cleanupPair(helper, centerA, centerB);
                })
                .thenSucceed();
    }

    /** (2) Entry through the back of A exits the back of B (two-sided sweep). */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void fallbackCrossesBackEntry(GameTestHelper helper) {
        BlockPos centerA = new BlockPos(0, 256, 0);
        BlockPos centerB = new BlockPos(0, 268, 0);
        placeRing(helper, centerA, Direction.NORTH);
        placeRing(helper, centerB, Direction.NORTH);
        Entity[] pigRef = new Entity[1];

        helper.startSequence()
                .thenIdle(75)
                .thenExecute(() -> {
                    assertFormed(helper, centerA, centerB);
                    beginDialFallback(helper, centerA, centerB);
                })
                .thenIdle(GateState.KAWOOSH_TICKS + 8)
                .thenExecute(() -> {
                    assertOpenFallback(helper, centerA, centerB);
                    pigRef[0] = spawnPig(helper, backOf(centerA, Direction.NORTH));
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    Entity pig = pigRef[0];
                    assertNearRel(helper, pig, backOf(centerA, Direction.NORTH), 1.5,
                            "pig should be seeded at A's back before crossing");
                    moveToRel(helper, pig, frontOf(centerA, Direction.NORTH));
                    pig.setDeltaMovement(0.0, 0.0, 0.0);
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    Entity pig = pigRef[0];
                    assertNearRel(helper, pig, backExitOf(centerB, Direction.NORTH), 2.5,
                            "back entry should exit B's back side");
                    Vec3 rel = helper.relativeVec(pig.position());
                    helper.assertTrue(rel.z > centerB.getZ(),
                            "back-exit pig should be on B's back (+Z for NORTH) side, rel=" + rel);
                    pig.discard();
                    cleanupPair(helper, centerA, centerB);
                })
                .thenSucceed();
    }

    /**
     * (3) NORTH -> EAST: southbound velocity becomes eastbound; yaw shifts by
     * mcYawDelta. Pig proxy for the SPEC player case (see class javadoc).
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void fallbackVelocityAndYawTransform(GameTestHelper helper) {
        BlockPos centerA = new BlockPos(0, 279, 0);
        BlockPos centerB = new BlockPos(0, 291, 0);
        placeRing(helper, centerA, Direction.NORTH);
        placeRing(helper, centerB, Direction.EAST);
        Entity[] pigRef = new Entity[1];

        helper.startSequence()
                .thenIdle(90)
                .thenExecute(() -> {
                    assertFormed(helper, centerA, centerB);
                    beginDialFallback(helper, centerA, centerB);
                })
                .thenIdle(GateState.KAWOOSH_TICKS + 8)
                .thenExecute(() -> {
                    assertOpenFallback(helper, centerA, centerB);
                    Entity pig = spawnPig(helper, frontOf(centerA, Direction.NORTH));
                    pig.setYRot(0.0F);
                    pig.setYHeadRot(0.0F);
                    pigRef[0] = pig;
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    Entity pig = pigRef[0];
                    moveToRel(helper, pig, backOf(centerA, Direction.NORTH));
                    pig.setYRot(0.0F);
                    pig.setYHeadRot(0.0F);
                    pig.setDeltaMovement(0.0, 0.0, 1.0); // southbound, through NORTH gate
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    Entity pig = pigRef[0];
                    assertNearRel(helper, pig, frontExitOf(centerB, Direction.EAST), 3.5,
                            "pig should exit B's (EAST) front side");
                    Vec3 rel = helper.relativeVec(pig.position());
                    helper.assertTrue(rel.x > centerB.getX(),
                            "pig should be on B's EAST front (+X) side, rel=" + rel);
                    Vec3 velocity = pig.getDeltaMovement();
                    helper.assertTrue(velocity.x > 0.35,
                            "exit velocity should be eastbound after N->E rotation, got " + velocity);
                    helper.assertTrue(Math.abs(velocity.z) < 0.45,
                            "exit velocity Z should be near zero after N->E rotation, got " + velocity);
                    helper.assertTrue(Math.abs(velocity.y) < 0.35,
                            "exit velocity Y should be near zero, got " + velocity);
                    double expectedDelta = FrameRotation.between(Facing4.NORTH, Facing4.EAST).mcYawDeltaDegrees();
                    double yawError = Math.abs(normalize180(pig.getYRot() - (0.0 + expectedDelta)));
                    helper.assertTrue(yawError < 25.0,
                            "yaw should shift by mcYawDelta " + expectedDelta + " (expected -90), error="
                                    + yawError + " yaw=" + pig.getYRot());
                    helper.assertTrue(Math.abs(pig.getXRot()) < 10.0,
                            "pitch must be unchanged by the yaw-only rotation, pitch=" + pig.getXRot());
                    pig.discard();
                    cleanupPair(helper, centerA, centerB);
                })
                .thenSucceed();
    }

    /** (4) Immediately re-crossing at the exit gate inside 20t must not teleport back. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void fallbackCooldownPreventsPingpong(GameTestHelper helper) {
        BlockPos centerA = new BlockPos(0, 302, 0);
        BlockPos centerB = new BlockPos(0, 314, 0);
        placeRing(helper, centerA, Direction.NORTH);
        placeRing(helper, centerB, Direction.NORTH);
        Entity[] pigRef = new Entity[1];

        helper.startSequence()
                .thenIdle(105)
                .thenExecute(() -> {
                    assertFormed(helper, centerA, centerB);
                    beginDialFallback(helper, centerA, centerB);
                })
                .thenIdle(GateState.KAWOOSH_TICKS + 8)
                .thenExecute(() -> {
                    assertOpenFallback(helper, centerA, centerB);
                    pigRef[0] = spawnPig(helper, frontOf(centerA, Direction.NORTH));
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    moveToRel(helper, pigRef[0], backOf(centerA, Direction.NORTH));
                    pigRef[0].setDeltaMovement(0.0, 0.0, 0.0);
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    Entity pig = pigRef[0];
                    assertNearRel(helper, pig, frontExitOf(centerB, Direction.NORTH), 2.5,
                            "first crossing should have teleported the pig to B's front exit");
                    // Move back through B's plane within the 20-tick cooldown:
                    // the sweep must be suppressed, the pig stays in B's area.
                    moveToRel(helper, pig, backOf(centerB, Direction.NORTH));
                    pig.setDeltaMovement(0.0, 0.0, 0.0);
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    Entity pig = pigRef[0];
                    assertNearRel(helper, pig, backOf(centerB, Direction.NORTH), 2.5,
                            "cooling pig should remain where it was placed at B (no ping-pong)");
                    double distToAExit = pig.position().distanceTo(
                            helper.absoluteVec(frontExitOf(centerA, Direction.NORTH)));
                    helper.assertTrue(distToAExit > 10.0,
                            "cooling pig must NOT be teleported back to A, distToAExit=" + distToAExit);
                    pig.discard();
                    cleanupPair(helper, centerA, centerB);
                })
                .thenSucceed();
    }

    /** (5) ItemEntity crosses with transformed velocity; age/pickup delay/stack preserved. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void fallbackItemCrosses(GameTestHelper helper) {
        BlockPos centerA = new BlockPos(0, 325, 0);
        BlockPos centerB = new BlockPos(0, 337, 0);
        placeRing(helper, centerA, Direction.NORTH);
        placeRing(helper, centerB, Direction.NORTH);
        ItemEntity[] itemRef = new ItemEntity[1];
        int[] ageBefore = new int[1];

        helper.startSequence()
                .thenIdle(120)
                .thenExecute(() -> {
                    assertFormed(helper, centerA, centerB);
                    beginDialFallback(helper, centerA, centerB);
                })
                .thenIdle(GateState.KAWOOSH_TICKS + 8)
                .thenExecute(() -> {
                    assertOpenFallback(helper, centerA, centerB);
                    Vec3 abs = helper.absoluteVec(frontOf(centerA, Direction.NORTH));
                    ItemEntity item = new ItemEntity(helper.getLevel(), abs.x, abs.y, abs.z,
                            new ItemStack(Items.DIAMOND, 1), 0.0, 0.0, 0.0);
                    item.setNoGravity(true);
                    item.setPickUpDelay(1000);
                    helper.getLevel().addFreshEntity(item);
                    itemRef[0] = item;
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    ItemEntity item = itemRef[0];
                    ageBefore[0] = item.getAge();
                    Vec3 abs = helper.absoluteVec(backOf(centerA, Direction.NORTH));
                    item.setPos(abs.x, abs.y, abs.z); // walk path (see moveToRel)
                    item.setDeltaMovement(0.0, 0.0, 0.6);
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    ItemEntity item = itemRef[0];
                    helper.assertTrue(item.isAlive() && !item.isRemoved(),
                            "item should still exist after crossing");
                    assertNearRel(helper, item, frontExitOf(centerB, Direction.NORTH), 3.5,
                            "item should exit B's front side");
                    helper.assertTrue(item.getAge() >= ageBefore[0],
                            "item age must be preserved across teleport (before=" + ageBefore[0]
                                    + ", after=" + item.getAge() + ")");
                    helper.assertTrue(item.hasPickUpDelay(),
                            "item pickup delay must be preserved across teleport");
                    helper.assertTrue(item.getItem().is(Items.DIAMOND) && item.getItem().getCount() == 1,
                            "item stack should be preserved, got " + item.getItem());
                    item.discard();
                    cleanupPair(helper, centerA, centerB);
                })
                .thenSucceed();
    }

    /** (6) Crossing at lateral 3.4 (hypot > 3.25 travel radius) must not teleport. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void fallbackApertureBlockedNoTeleport(GameTestHelper helper) {
        BlockPos centerA = new BlockPos(0, 348, 0);
        BlockPos centerB = new BlockPos(0, 360, 0);
        placeRing(helper, centerA, Direction.NORTH);
        placeRing(helper, centerB, Direction.NORTH);
        Entity[] pigRef = new Entity[1];
        // u = 3.4 along right (+X for NORTH), feet v = -0.5 -> hypot ~3.44 > 3.25.
        Vec3 frontWide = framePoint(centerA, Direction.NORTH, 3.4, -0.5, 2.0);
        Vec3 backWide = framePoint(centerA, Direction.NORTH, 3.4, -0.5, -2.0);

        helper.startSequence()
                .thenIdle(135)
                .thenExecute(() -> {
                    assertFormed(helper, centerA, centerB);
                    beginDialFallback(helper, centerA, centerB);
                })
                .thenIdle(GateState.KAWOOSH_TICKS + 8)
                .thenExecute(() -> {
                    assertOpenFallback(helper, centerA, centerB);
                    pigRef[0] = spawnPig(helper, frontWide);
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    moveToRel(helper, pigRef[0], backWide);
                    pigRef[0].setDeltaMovement(0.0, 0.0, 0.0);
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    Entity pig = pigRef[0];
                    assertNearRel(helper, pig, backWide, 2.5,
                            "wide-crossing pig should stay at A's back side (no teleport)");
                    double distToBExit = pig.position().distanceTo(
                            helper.absoluteVec(frontExitOf(centerB, Direction.NORTH)));
                    helper.assertTrue(distToBExit > 10.0,
                            "pig must not appear at B after an off-aperture crossing, dist=" + distToBExit);
                    pig.discard();
                    cleanupPair(helper, centerA, centerB);
                })
                .thenSucceed();
    }

    /**
     * (7) External teleport across the plane must NOT false-cross
     * (REVIEW-teleporter §4): the pig is seeded on A's front side, then
     * moved behind the plane by a real {@code teleportTo} (moveTo-family
     * write pins {@code xo} to the destination). The teleporter re-seeds
     * instead of sweeping, so the pig stays exactly where the teleport
     * put it and never appears at B.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void fallbackExternalTeleportNoFalseCross(GameTestHelper helper) {
        // Time-shared band 233/245 (test 1's pair, done ~t86): centre Y >371
        // is unbuildable at origin Y=-60 (ring top would exceed 319), so
        // late placement is the only way to add tests (IP/StartupReset precedent).
        BlockPos centerA = new BlockPos(0, 233, 0);
        BlockPos centerB = new BlockPos(0, 245, 0);
        Entity[] pigRef = new Entity[1];

        helper.startSequence()
                .thenIdle(95)
                .thenExecute(() -> {
                    placeRing(helper, centerA, Direction.NORTH);
                    placeRing(helper, centerB, Direction.NORTH);
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    assertFormed(helper, centerA, centerB);
                    beginDialFallback(helper, centerA, centerB);
                })
                .thenIdle(GateState.KAWOOSH_TICKS + 8)
                .thenExecute(() -> {
                    assertOpenFallback(helper, centerA, centerB);
                    pigRef[0] = spawnPig(helper, frontOf(centerA, Direction.NORTH));
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    Entity pig = pigRef[0];
                    assertNearRel(helper, pig, frontOf(centerA, Direction.NORTH), 2.0,
                            "pig should be seeded at A's front before the external teleport");
                    Vec3 abs = helper.absoluteVec(backOf(centerA, Direction.NORTH));
                    pig.teleportTo(abs.x, abs.y, abs.z);
                    pig.setDeltaMovement(0.0, 0.0, 0.0);
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    Entity pig = pigRef[0];
                    assertNearRel(helper, pig, backOf(centerA, Direction.NORTH), 2.5,
                            "externally teleported pig should stay where the teleport put it");
                    double distToBExit = pig.position().distanceTo(
                            helper.absoluteVec(frontExitOf(centerB, Direction.NORTH)));
                    helper.assertTrue(distToBExit > 10.0,
                            "pig must NOT be gate-transported to B after an external teleport, dist=" + distToBExit);
                    pig.discard();
                    cleanupPair(helper, centerA, centerB);
                })
                .thenSucceed();
    }

    /**
     * (8) Fast swept crossing (REVIEW-teleporter obligation #6): Post-tick
     * samples 50 blocks apart straddling the plane, NEITHER inside the
     * ±4.5 true influence — only the MAX_STEP-expanded scan + segment
     * prefilter can catch this. Scripted as a position jump because
     * detection is sample-based (velocity only feeds the exit transform;
     * a literal 50 b/t delta-movement would overshoot the scan box during
     * the pig's own tick travel and test the wrong thing).
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void fallbackFastCross50PerTick(GameTestHelper helper) {
        // Time-shared band 256/268 (test 2's pair, done ~t101); see test 7.
        BlockPos centerA = new BlockPos(0, 256, 0);
        BlockPos centerB = new BlockPos(0, 268, 0);
        Entity[] pigRef = new Entity[1];
        Vec3 farBack = framePoint(centerA, Direction.NORTH, 0.0, -0.5, -25.0);
        Vec3 farFront = framePoint(centerA, Direction.NORTH, 0.0, -0.5, 25.0);

        helper.startSequence()
                .thenIdle(110)
                .thenExecute(() -> {
                    placeRing(helper, centerA, Direction.NORTH);
                    placeRing(helper, centerB, Direction.NORTH);
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    assertFormed(helper, centerA, centerB);
                    beginDialFallback(helper, centerA, centerB);
                })
                .thenIdle(GateState.KAWOOSH_TICKS + 8)
                .thenExecute(() -> {
                    assertOpenFallback(helper, centerA, centerB);
                    pigRef[0] = spawnPig(helper, farBack);
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    Entity pig = pigRef[0];
                    assertNearRel(helper, pig, farBack, 2.0,
                            "pig should be seeded 25 blocks behind A's plane (expanded zone)");
                    moveToRel(helper, pig, farFront);
                    pig.setDeltaMovement(0.0, 0.0, -1.0);
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    Entity pig = pigRef[0];
                    // Back-of-A entry (d=-25 -> +25) exits B's BACK side (obligation #10).
                    assertNearRel(helper, pig, backExitOf(centerB, Direction.NORTH), 4.0,
                            "fast-crossing pig should be transported to B's back exit");
                    double distToLand = pig.position().distanceTo(helper.absoluteVec(farFront));
                    helper.assertTrue(distToLand > 10.0,
                            "fast pig must not still be at its A-side landing spot, dist=" + distToLand);
                    pig.discard();
                    cleanupPair(helper, centerA, centerB);
                })
                .thenSucceed();
    }

    /**
     * (9) Wide entity / point crossing (obligation #7, SPEC §9.1 point
     * model): an iron golem (1.4 wide) centred 0.5 in front of the plane —
     * leading edge already 0.2 past the plane — must NOT trigger; moving
     * its CENTRE across the plane must. Asserts the documented behaviour
     * as-is (no leading-edge sweep; see FallbackTeleporter javadoc).
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void fallbackWideEntityCentreCrossing(GameTestHelper helper) {
        // Time-shared band 279/291 (test 3's pair, done ~t116); see test 7.
        BlockPos centerA = new BlockPos(0, 279, 0);
        BlockPos centerB = new BlockPos(0, 291, 0);
        Entity[] golemRef = new Entity[1];
        Vec3 edgePast = framePoint(centerA, Direction.NORTH, 0.0, -0.5, 0.5);
        Vec3 centreBack = framePoint(centerA, Direction.NORTH, 0.0, -0.5, -0.5);

        helper.startSequence()
                .thenIdle(125)
                .thenExecute(() -> {
                    placeRing(helper, centerA, Direction.NORTH);
                    placeRing(helper, centerB, Direction.NORTH);
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    assertFormed(helper, centerA, centerB);
                    beginDialFallback(helper, centerA, centerB);
                })
                .thenIdle(GateState.KAWOOSH_TICKS + 8)
                .thenExecute(() -> {
                    assertOpenFallback(helper, centerA, centerB);
                    Entity golem = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, edgePast);
                    golem.setNoGravity(true);
                    golem.setDeltaMovement(0.0, 0.0, 0.0);
                    golemRef[0] = golem;
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    Entity golem = golemRef[0];
                    assertNearRel(helper, golem, edgePast, 2.0,
                            "golem centre in front of plane (edge past it) should seed without crossing");
                    double distToBExit = golem.position().distanceTo(
                            helper.absoluteVec(frontExitOf(centerB, Direction.NORTH)));
                    helper.assertTrue(distToBExit > 10.0,
                            "partial-body overlap must not transport the golem, dist=" + distToBExit);
                    moveToRel(helper, golem, centreBack);
                    golem.setDeltaMovement(0.0, 0.0, 0.0);
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    Entity golem = golemRef[0];
                    assertNearRel(helper, golem, frontExitOf(centerB, Direction.NORTH), 3.5,
                            "centre crossing should transport the wide golem to B's front exit");
                    golem.discard();
                    cleanupPair(helper, centerA, centerB);
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------
    // Shared helpers
    // ------------------------------------------------------------------

    private static void assertFormed(GameTestHelper helper, BlockPos centerA, BlockPos centerB) {
        helper.assertTrue(masterBE(helper, centerA).isFormed(), "ring A should be formed");
        helper.assertTrue(masterBE(helper, centerB).isFormed(), "ring B should be formed");
    }

    private static void assertOpenFallback(GameTestHelper helper, BlockPos centerA, BlockPos centerB) {
        GateBlockEntity beA = masterBE(helper, centerA);
        GateBlockEntity beB = masterBE(helper, centerB);
        helper.assertTrue(beA.isOpen() && beB.isOpen(),
                "both ends should be OPEN, got A=" + beA.getState() + " B=" + beB.getState());
        helper.assertTrue(beA.getBridgeMode() == BridgeMode.FALLBACK
                        && beB.getBridgeMode() == BridgeMode.FALLBACK,
                "both ends must be FALLBACK for this test, got A=" + beA.getBridgeMode()
                        + " B=" + beB.getBridgeMode());
        helper.assertTrue(beA.getConnectionId() != null
                        && beA.getConnectionId().equals(beB.getConnectionId()),
                "both ends should share one connectionId");
    }

    /**
     * Dials A -> B as a FALLBACK connection (see class javadoc for why the
     * IP config holder is flipped for this one synchronous call).
     */
    private static void beginDialFallback(GameTestHelper helper, BlockPos centerA, BlockPos centerB) {
        GateBlockEntity beA = masterBE(helper, centerA);
        GateBlockEntity beB = masterBE(helper, centerB);
        String addressB = expectedAddress(helper, centerB);

        Boolean previousIp = null;
        try {
            previousIp = DoomgateConfig.IP_BRIDGE_ENABLED.get();
            DoomgateConfig.IP_BRIDGE_ENABLED.set(false);
            DoomgateConfig.FALLBACK_TELEPORT_ENABLED.set(true); // test-only; file default is already true
        } catch (RuntimeException ignored) {
            previousIp = null; // fall through: reflective fallback below handles IP mode
        }
        boolean begun;
        try {
            begun = beA.tryBeginDial(addressB);
        } finally {
            if (previousIp != null) {
                try {
                    DoomgateConfig.IP_BRIDGE_ENABLED.set(previousIp);
                } catch (RuntimeException ignored) {
                    // best-effort restore; set() without save() never touches the file
                }
            }
        }
        helper.assertTrue(begun, "fallback dial should begin");
        if (beA.getBridgeMode() != BridgeMode.FALLBACK || beB.getBridgeMode() != BridgeMode.FALLBACK) {
            forceFallbackReflectively(helper, beA, beB);
        }
    }

    /** Test-only belt-and-braces: force FALLBACK on both BEs + the persisted record. */
    private static void forceFallbackReflectively(GameTestHelper helper, GateBlockEntity beA, GateBlockEntity beB) {
        try {
            Field field = GateBlockEntity.class.getDeclaredField("bridgeMode");
            field.setAccessible(true);
            field.set(beA, BridgeMode.FALLBACK);
            field.set(beB, BridgeMode.FALLBACK);
            UUID connId = beA.getConnectionId();
            if (connId != null) {
                var data = new ConnectionManager(helper.getLevel().getServer()).data();
                data.findConnection(connId).ifPresent(old -> {
                    data.removeConnection(old.connId());
                    data.addConnection(new ConnectionRecord(old.connId(), old.srcGateId(), old.dstGateId(),
                            BridgeMode.FALLBACK, old.openedAtGameTime(), old.expiresAtGameTime()));
                });
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            helper.assertTrue(false, "reflective FALLBACK force failed: " + e);
        }
    }

    private static void cleanupPair(GameTestHelper helper, BlockPos centerA, BlockPos centerB) {
        try {
            masterBE(helper, centerA).closeGate("test cleanup");
        } catch (RuntimeException ignored) {
            // already closed/not formed: unregister below still cleans the registry
        }
        ConnectionManager manager = manager(helper);
        manager.unregisterGate(expectedAddress(helper, centerA));
        manager.unregisterGate(expectedAddress(helper, centerB));
    }

    private static Entity spawnPig(GameTestHelper helper, Vec3 relPos) {
        Entity pig = helper.spawnWithNoFreeWill(EntityType.PIG, relPos);
        pig.setNoGravity(true);
        pig.setDeltaMovement(0.0, 0.0, 0.0);
        return pig;
    }

    /**
     * Scripted one-tick "walk" via {@code setPos} — the write path vanilla
     * {@code move()} uses (it never pins {@code xo/yo/zo}). Deliberately NOT
     * {@code moveTo}: that is the teleport-family write the teleporter now
     * detects as an external move (REVIEW-teleporter §4), so walk-by-moveTo
     * would (correctly) re-seed instead of crossing. The external-teleport
     * test below uses real {@code teleportTo} for exactly that contrast.
     */
    private static void moveToRel(GameTestHelper helper, Entity entity, Vec3 relPos) {
        Vec3 abs = helper.absoluteVec(relPos);
        entity.setPos(abs.x, abs.y, abs.z);
    }

    private static void assertNearRel(GameTestHelper helper, Entity entity, Vec3 relExpected,
                                      double maxDist, String message) {
        Vec3 expected = helper.absoluteVec(relExpected);
        double dist = entity.position().distanceTo(expected);
        helper.assertTrue(dist <= maxDist,
                message + " dist=" + dist + " pos=" + entity.position() + " expected=" + expected);
    }

    private static double normalize180(double degrees) {
        double a = degrees % 360.0;
        if (a <= -180.0) {
            a += 360.0;
        } else if (a > 180.0) {
            a -= 360.0;
        }
        return a;
    }

    // ------------------------------------------------------------------
    // Frame-relative placement (relative coords; rotation is identity in
    // this harness — see GateLifecycleGameTests, which relies on the same)
    // ------------------------------------------------------------------

    /** Point at lateral {@code u}, vertical offset {@code v} from centre, signed plane distance {@code d}. */
    private static Vec3 framePoint(BlockPos centerRel, Direction facing, double u, double v, double d) {
        double rightX = 0.0, rightZ = 0.0, normalX = 0.0, normalZ = 0.0;
        switch (facing) {
            case NORTH -> { rightX = 1.0; normalZ = -1.0; }
            case EAST -> { rightZ = 1.0; normalX = 1.0; }
            case SOUTH -> { rightX = -1.0; normalZ = 1.0; }
            case WEST -> { rightZ = -1.0; normalX = -1.0; }
            default -> throw new IllegalArgumentException("not horizontal: " + facing);
        }
        return new Vec3(
                centerRel.getX() + 0.5 + rightX * u + normalX * d,
                centerRel.getY() + 0.5 + v,
                centerRel.getZ() + 0.5 + rightZ * u + normalZ * d);
    }

    /** Feet position 2 blocks in front of the plane, centred (feet at centre-block Y, v=-0.5). */
    private static Vec3 frontOf(BlockPos centerRel, Direction facing) {
        return framePoint(centerRel, facing, 0.0, -0.5, 2.0);
    }

    /** Feet position 2 blocks behind the plane, centred. */
    private static Vec3 backOf(BlockPos centerRel, Direction facing) {
        return framePoint(centerRel, facing, 0.0, -0.5, -2.0);
    }

    /** Expected core exit point 1.25 in front of the plane, centred (STEP_OUT). */
    private static Vec3 frontExitOf(BlockPos centerRel, Direction facing) {
        return framePoint(centerRel, facing, 0.0, -0.5, 1.25);
    }

    /** Expected core exit point 1.25 behind the plane, centred. */
    private static Vec3 backExitOf(BlockPos centerRel, Direction facing) {
        return framePoint(centerRel, facing, 0.0, -0.5, -1.25);
    }

    // ------------------------------------------------------------------
    // Ring placement / lookup (generalised from GateLifecycleGameTests)
    // ------------------------------------------------------------------

    private static void placeRing(GameTestHelper helper, BlockPos centerRel, Direction facing) {
        helper.setBlock(centerRel.offset(0, -6, 0), Blocks.STONE); // solid support under master (0,-5)
        BlockState gateState = ModBlocks.GATE_BLOCK.defaultBlockState().setValue(GateBlock.FACING, facing);
        BlockState chevronState = ModBlocks.CHEVRON_BLOCK.defaultBlockState().setValue(ChevronBlock.FACING, facing);
        int facingIndex = GateDetector.facingIndex(facing);
        for (Offset offset : GateGeometry.RING_OFFSETS) {
            int[] delta = GateGeometry.worldDelta(offset, facingIndex);
            helper.setBlock(new BlockPos(centerRel.getX() + delta[0],
                    centerRel.getY() + delta[1], centerRel.getZ() + delta[2]), gateState);
        }
        for (Offset offset : GateGeometry.RUNE_SOCKET_OFFSETS) {
            int[] delta = GateGeometry.worldDelta(offset, facingIndex);
            helper.setBlock(new BlockPos(centerRel.getX() + delta[0],
                    centerRel.getY() + delta[1], centerRel.getZ() + delta[2]), chevronState);
        }
    }

    private static GateBlockEntity masterBE(GameTestHelper helper, BlockPos centerRel) {
        return helper.getBlockEntity(centerRel.below(5)); // master cell (0,-5)
    }

    private static String expectedAddress(GameTestHelper helper, BlockPos centerRel) {
        return GateAddressing.canonical(GateAddressing.addressFor(
                helper.getLevel().dimension(), helper.absolutePos(centerRel)));
    }

    private static ConnectionManager manager(GameTestHelper helper) {
        return new ConnectionManager(helper.getLevel().getServer());
    }
}
