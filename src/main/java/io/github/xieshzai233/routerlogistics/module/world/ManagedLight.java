package io.github.xieshzai233.routerlogistics.module.world;

import io.github.xieshzai233.routerlogistics.integration.Options;

import io.github.xieshzai233.routerlogistics.ServerPolicy;
import io.github.xieshzai233.routerlogistics.RouterLogistics;
import me.desht.modularrouters.block.tile.ModularRouterBlockEntity;
import me.desht.modularrouters.core.ModItems;
import me.desht.modularrouters.item.augment.AugmentItem.AugmentCounter;
import me.desht.modularrouters.logic.ModuleTarget;
import me.desht.modularrouters.logic.RouterRedstoneBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.shapes.*;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.registries.DeferredRegister;

import java.util.*;
import java.util.function.Supplier;

/** Only this private block can be reclaimed. Never claim vanilla light blocks or replace water. */
@net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid = RouterLogistics.ID)
public final class ManagedLight extends Block {
    private static final IntegerProperty LIGHT = BlockStateProperties.LEVEL;
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(net.minecraft.core.registries.Registries.BLOCK, RouterLogistics.ID);
    private static final Supplier<ManagedLight> BLOCK = BLOCKS.register("projected_light", ManagedLight::new);
    private static final Map<ModularRouterBlockEntity, List<Source>> SOURCES = new WeakHashMap<>();
    private static final Map<ServerLevel, Map<BlockPos, Map<Source, Long>>> OWNERS = new WeakHashMap<>();
    public static final int COST = LightBudget.COST;

    public static void register(IEventBus bus) { BLOCKS.register(bus); }

    private ManagedLight() {
        super(BlockBehaviour.Properties.of().noCollission().noOcclusion().replaceable().noLootTable()
                .lightLevel(s -> s.getValue(LIGHT)));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(LIGHT); }
    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.INVISIBLE; }
    @Override public VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext ctx) {
        return Shapes.empty();
    }

    private static final class Source {
        final ItemStack stack;
        final List<BlockPos> positions;
        final RouterRedstoneBehaviour control;
        final int brightness;
        boolean selected;
        final LightBudget.Tick payment = new LightBudget.Tick();
        final Set<BlockPos> lit = new HashSet<>();
        Source(ItemStack stack, List<ModuleTarget> targets) {
            this.stack = stack;
            positions = targets.stream().map(t -> t.gPos.pos()).distinct().limit(LightBudget.POINTS).toList();
            brightness = Options.brightness(stack);
            control = new AugmentCounter(stack).getAugmentCount(ModItems.REDSTONE_AUGMENT.get()) > 0
                    ? me.desht.modularrouters.util.ModuleHelper.getRedstoneBehaviour(stack) : RouterRedstoneBehaviour.ALWAYS;
        }
    }

    static void attach(ModularRouterBlockEntity router, ItemStack stack, List<ModuleTarget> targets) {
        if (router.getLevel() instanceof ServerLevel && !targets.isEmpty())
            SOURCES.computeIfAbsent(router, k -> new ArrayList<>()).add(new Source(stack, targets));
    }

    static void detach(ModularRouterBlockEntity router, ItemStack stack) {
        if (!(router.getLevel() instanceof ServerLevel level)) return;
        var sources = SOURCES.get(router);
        if (sources == null) return;
        for (var source : sources) if (source.stack == stack) release(level, source);
        sources.removeIf(s -> s.stack == stack);
        if (sources.isEmpty()) SOURCES.remove(router);
    }

    // The router decides which modules run, including early termination and canceled execution events.
    public static void beginPass(ModularRouterBlockEntity router) {
        var sources = SOURCES.get(router);
        if (sources != null) for (var s : sources) s.selected = false;
    }

    public static int litCount(ModularRouterBlockEntity router, ItemStack stack) {
        var sources = SOURCES.get(router);
        if (sources != null) for (var source : sources) if (source.stack == stack) return source.lit.size();
        return 0;
    }

    static boolean select(ModularRouterBlockEntity router, ItemStack stack) {
        var sources = SOURCES.get(router);
        if (sources != null) for (var s : sources) if (s.stack == stack) {
            if (!(router.getLevel() instanceof ServerLevel level)) return false;
            s.selected = true;
            // MR reads the result immediately for termination and active state.
            // The router already checked both redstone modes for this pass.
            if (router.isRemoved() || s.brightness == 0 || router.getUpgradeCount(ModItems.ENERGY_UPGRADE.get()) == 0) {
                release(level, s);
                return false;
            }
            update(router, level, s);
            return !s.lit.isEmpty();
        }
        return false;
    }

    /** Called once per real server tick, independent of module rate, eco mode and speed upgrades. */
    public static void maintain(ModularRouterBlockEntity router, boolean pulse) {
        if (!(router.getLevel() instanceof ServerLevel level)) return;
        var sources = SOURCES.get(router);
        if (sources == null) return;
        boolean powered = router.getRedstonePower() > 0;
        boolean enabled = ServerPolicy.enabled("light_module") && !router.isRemoved() && router.getUpgradeCount(ModItems.ENERGY_UPGRADE.get()) > 0
                && router.getRedstoneBehaviour().shouldRun(powered, pulse);
        for (var s : List.copyOf(sources)) {
            if (!s.selected || !enabled || s.brightness == 0 || !s.control.shouldRun(powered, pulse)) {
                release(level, s);
                continue;
            }
            update(router, level, s);
        }
    }

    private static void update(ModularRouterBlockEntity router, ServerLevel level, Source s) {
        if (!s.payment.begin(level.getGameTime())) return;
        var energy = router.getEnergyStorage();
        int allowed = ServerPolicy.lightTargets();
        for (BlockPos pos : s.positions) {
            if (allowed-- <= 0 || s.stack.isEmpty() || router.isRemoved() || !level.isLoaded(pos) || !level.getWorldBorder().isWithinBounds(pos)
                    || !level.mayInteract(router.getFakePlayer(), pos) || energy.extractEnergy(COST, true) != COST) {
                unclaim(level, s, pos);
                continue;
            }
            var state = level.getBlockState(pos);
            if (!state.is(BLOCK.get())) {
                if (!state.isAir() || !place(level, router, pos, s.brightness)) {
                    unclaim(level, s, pos);
                    continue;
                }
            }
            if (energy.extractEnergy(COST, false) != COST) {
                unclaim(level, s, pos);
                refresh(level, pos);
                continue;
            }
            var current = level.getBlockState(pos);
            if (!current.is(BLOCK.get())) { unclaim(level, s, pos); continue; }
            var owners = OWNERS.computeIfAbsent(level, k -> new HashMap<>())
                    .computeIfAbsent(pos, k -> new IdentityHashMap<>());
            owners.put(s, level.getGameTime());
            s.lit.add(pos);
            if (current.getValue(LIGHT) < s.brightness) refresh(level, pos);
        }
    }

    private static boolean place(ServerLevel level, ModularRouterBlockEntity router, BlockPos pos, int light) {
        var snapshot = BlockSnapshot.create(level.dimension(), level, pos);
        if (!level.setBlock(pos, BLOCK.get().defaultBlockState().setValue(LIGHT, light), UPDATE_CLIENTS)) return false;
        if (ForgeEventFactory.onBlockPlace(router.getFakePlayer(), snapshot, Direction.UP)) {
            if (level.getBlockState(pos).is(BLOCK.get())) snapshot.restore(true, true);
            return false;
        }
        return level.getBlockState(pos).is(BLOCK.get());
    }

    private static void release(ServerLevel level, Source s) {
        if (!s.lit.isEmpty()) for (var pos : List.copyOf(s.lit)) unclaim(level, s, pos);
    }

    private static void unclaim(ServerLevel level, Source s, BlockPos pos) {
        if (!s.lit.remove(pos)) return;
        var map = OWNERS.get(level);
        if (map == null || !map.containsKey(pos)) return;
        map.get(pos).remove(s);
        refresh(level, pos);
    }

    // A scheduled block tick cannot run in an unloaded chunk. Also prune stale owners in memory.
    @net.minecraftforge.eventbus.api.SubscribeEvent
    public static void prune(net.minecraftforge.event.TickEvent.LevelTickEvent event) {
        if (event.phase != net.minecraftforge.event.TickEvent.Phase.END || !(event.level instanceof ServerLevel level) || level.getGameTime() % 10 != 0) return;
        var map = OWNERS.get(level);
        if (map == null) return;
        for (var pos : List.copyOf(map.keySet())) {
            var owners = map.get(pos);
            if (owners != null && owners.values().stream().anyMatch(t -> LightBudget.expired(t, level.getGameTime())))
                refresh(level, pos);
        }
    }

    /** Lease expiry also covers a removed or unloaded router, and saved lights after a restart. */
    private static void refresh(ServerLevel level, BlockPos pos) {
        var map = OWNERS.get(level);
        int best = 0;
        if (map != null && map.containsKey(pos)) {
            var owners = map.get(pos);
            best = LightBudget.refresh(owners, level.getGameTime(), s -> s.brightness, s -> s.lit.remove(pos));
            if (owners.isEmpty()) map.remove(pos);
        }
        if (!level.isLoaded(pos)) return;
        var state = level.getBlockState(pos);
        if (!state.is(BLOCK.get())) return;
        if (best == 0) level.removeBlock(pos, false);
        else if (best != state.getValue(LIGHT)) level.setBlock(pos, state.setValue(LIGHT, best), UPDATE_CLIENTS);
    }

    @Override public void onPlace(BlockState state, net.minecraft.world.level.Level level, BlockPos pos,
                                     BlockState old, boolean moving) {
        if (!level.isClientSide && !old.is(this)) level.scheduleTick(pos, this, 10);
    }
    @Override public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        refresh(level, pos);
        if (level.getBlockState(pos).is(this)) level.scheduleTick(pos, this, 10);
    }
}
