package io.github.lakelandcleckner.cclink;

import com.simibubi.create.api.behaviour.movement.MovementBehaviour;
import com.simibubi.create.api.registry.CreateBuiltInRegistries;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.Contraption;
import com.simibubi.create.content.contraptions.ControlledContraptionEntity;
import com.simibubi.create.content.contraptions.OrientedContraptionEntity;
import com.simibubi.create.content.contraptions.actors.contraptionControls.ContraptionControlsMovement;
import com.simibubi.create.content.contraptions.actors.contraptionControls.ContraptionDisableActorPacket;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.contraptions.gantry.GantryContraptionEntity;
import com.simibubi.create.content.trains.entity.Carriage;
import com.simibubi.create.content.trains.entity.CarriageContraptionEntity;
import com.simibubi.create.content.trains.entity.Train;
import com.simibubi.create.content.trains.station.GlobalStation;
import dan200.computercraft.api.detail.BlockReference;
import dan200.computercraft.api.detail.VanillaDetailRegistries;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.IPeripheral;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.network.PacketDistributor;
import org.apache.commons.lang3.tuple.MutablePair;

import java.util.*;

/**
 * Peripheral handed to a CC computer riding a Create contraption (via CCCCC).
 * Type "contraption_link". All methods run on the server thread.
 */
public final class ContraptionPeripheral implements IPeripheral {
    private static final int INSPECT_RANGE = 8;
    private final MovementContext ctx;

    public ContraptionPeripheral(MovementContext ctx) {
        this.ctx = ctx;
    }

    public MovementContext context() {
        return ctx;
    }

    @Override
    public String getType() {
        return "contraption_link";
    }

    @Override
    public boolean equals(IPeripheral other) {
        return other instanceof ContraptionPeripheral p && p.ctx == ctx;
    }

    // ---------- helpers ----------

    private Contraption contraption() throws LuaException {
        Contraption c = ctx.contraption;
        if (c == null) throw new LuaException("Not on a contraption");
        return c;
    }

    private AbstractContraptionEntity entity() throws LuaException {
        AbstractContraptionEntity e = contraption().entity;
        if (e == null || !e.isAlive()) throw new LuaException("Contraption is not moving right now");
        return e;
    }

    private static Map<String, Object> vec(Vec3 v) {
        Map<String, Object> m = new HashMap<>();
        m.put("x", v.x);
        m.put("y", v.y);
        m.put("z", v.z);
        return m;
    }

    private static Map<String, Object> pos(BlockPos p) {
        Map<String, Object> m = new HashMap<>();
        m.put("x", p.getX());
        m.put("y", p.getY());
        m.put("z", p.getZ());
        return m;
    }

    private static String id(BlockState s) {
        return BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString();
    }

    private static String id(Item i) {
        return BuiltInRegistries.ITEM.getKey(i).toString();
    }

    private Vec3 computerPos() throws LuaException {
        if (ctx.position != null) return ctx.position;
        AbstractContraptionEntity e = entity();
        return e.toGlobalVector(Vec3.atCenterOf(ctx.localPos), 1.0f);
    }

    private IItemHandler items() throws LuaException {
        return contraption().getStorage().getAllItems();
    }

    private IFluidHandler fluids() throws LuaException {
        return contraption().getStorage().getFluids();
    }

    private static boolean isComputerCraft(ItemStack stack) {
        return stack != null && !stack.isEmpty() && id(stack.getItem()).startsWith("computercraft:");
    }

    private static String kindOf(AbstractContraptionEntity e) {
        if (e instanceof CarriageContraptionEntity) return "train";
        if (e instanceof GantryContraptionEntity) return "gantry";
        if (e instanceof ControlledContraptionEntity) return "controlled";
        if (e instanceof OrientedContraptionEntity) return e.getVehicle() instanceof AbstractMinecart ? "minecart" : "oriented";
        return "other";
    }

    private AbstractMinecart cart() throws LuaException {
        Entity v = entity().getVehicle();
        if (v instanceof AbstractMinecart cart) return cart;
        throw new LuaException("This contraption is not riding a minecart");
    }

    // ---------- where am I ----------

    /** Basic summary: kind, contraption type, position, speed, stalled. */
    @LuaFunction(mainThread = true)
    public final Map<String, Object> getInfo() throws LuaException {
        Contraption c = contraption();
        AbstractContraptionEntity e = entity();
        Map<String, Object> m = new HashMap<>();
        m.put("kind", kindOf(e));
        ResourceLocation type = CreateBuiltInRegistries.CONTRAPTION_TYPE.getKey(c.getType());
        m.put("type", type == null ? "unknown" : type.toString());
        m.put("name", e.getContraptionName().getString());
        m.put("dimension", e.level().dimension().location().toString());
        m.put("position", vec(computerPos()));
        Vec3 mv = e.getVehicle() != null ? e.getVehicle().getDeltaMovement() : (e.isStalled() || ctx.motion == null ? Vec3.ZERO : ctx.motion);
        m.put("speed", mv.length() * 20.0);
        m.put("stalled", e.isStalled());
        m.put("blocks", c.getBlocks().size());
        m.put("actors", c.getActors().size());
        return m;
    }

    /** World position of this computer: x, y, z (decimals) and blockX, blockY, blockZ. */
    @LuaFunction(mainThread = true)
    public final Map<String, Object> getPosition() throws LuaException {
        Vec3 p = computerPos();
        Map<String, Object> m = vec(p);
        BlockPos b = BlockPos.containing(p);
        m.put("blockX", b.getX());
        m.put("blockY", b.getY());
        m.put("blockZ", b.getZ());
        m.put("dimension", ctx.world.dimension().location().toString());
        return m;
    }

    /** Movement in blocks per second (x, y, z, speed). */
    @LuaFunction(mainThread = true)
    public final Map<String, Object> getVelocity() throws LuaException {
        AbstractContraptionEntity e = entity();
        Vec3 v;
        if (e.getVehicle() != null) v = e.getVehicle().getDeltaMovement().scale(20.0);
        else if (e.isStalled()) v = Vec3.ZERO;
        else v = ctx.motion == null ? Vec3.ZERO : ctx.motion.scale(20.0);
        Map<String, Object> m = vec(v);
        m.put("speed", v.length());
        return m;
    }

    /** Rotation: yaw/pitch for carts and trains, angle/axis for bearings. Also the world direction the computer's front faces. */
    @LuaFunction(mainThread = true)
    public final Map<String, Object> getRotation() throws LuaException {
        AbstractContraptionEntity e = entity();
        Map<String, Object> m = new HashMap<>();
        if (e instanceof OrientedContraptionEntity o) {
            m.put("yaw", (double) o.yaw);
            m.put("pitch", (double) o.pitch);
            m.put("initialFacing", o.getInitialOrientation().getSerializedName());
        }
        if (e instanceof ControlledContraptionEntity c) {
            m.put("angle", (double) c.getAngle(1.0f));
            Direction.Axis axis = c.getRotationAxis();
            if (axis != null) m.put("axis", axis.getSerializedName());
        }
        if (ctx.state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING) && ctx.rotation != null) {
            Direction f = ctx.state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING);
            Vec3 world = ctx.rotation.apply(Vec3.atLowerCornerOf(f.getNormal()));
            m.put("facing", vec(world));
            m.put("facingName", Direction.getNearest(world.x, world.y, world.z).getSerializedName());
        }
        return m;
    }

    /** For bearings, pistons, pulleys and gantries: the block driving the contraption. */
    @LuaFunction(mainThread = true)
    public final Map<String, Object> getController() throws LuaException {
        AbstractContraptionEntity e = entity();
        Map<String, Object> m = new HashMap<>();
        m.put("kind", kindOf(e));
        Entity v = e.getVehicle();
        if (v != null) {
            m.put("vehicle", BuiltInRegistries.ENTITY_TYPE.getKey(v.getType()).toString());
            m.put("vehiclePosition", vec(v.position()));
        }
        Vec3 anchor = e.getAnchorVec();
        m.put("anchor", vec(anchor));
        BlockPos a = contraption().anchor;
        if (a != null) {
            m.put("anchorBlock", pos(a));
            m.put("anchorBlockName", id(e.level().getBlockState(a)));
        }
        return m;
    }

    // ---------- what is on board ----------

    /** Every actor (drills, saws, harvesters, ...) with its offset from this computer, whether it is active and what it is breaking. */
    @LuaFunction(mainThread = true)
    public final List<Map<String, Object>> getActors() throws LuaException {
        Contraption c = contraption();
        List<Map<String, Object>> out = new ArrayList<>();
        for (MutablePair<StructureTemplate.StructureBlockInfo, MovementContext> pair : c.getActors()) {
            MovementContext a = pair.right;
            if (a == null) continue;
            Map<String, Object> m = new HashMap<>();
            m.put("name", id(pair.left.state()));
            m.put("offset", pos(pair.left.pos().subtract(ctx.localPos)));
            m.put("active", !a.disabled);
            m.put("stalled", a.stall);
            Map<String, Object> breaking = breakingInfo(a);
            if (breaking != null) m.put("breaking", breaking);
            out.add(m);
        }
        return out;
    }

    /** Just the blocks the drills/saws are breaking right now. */
    @LuaFunction(mainThread = true)
    public final List<Map<String, Object>> getMining() throws LuaException {
        Contraption c = contraption();
        List<Map<String, Object>> out = new ArrayList<>();
        for (MutablePair<StructureTemplate.StructureBlockInfo, MovementContext> pair : c.getActors()) {
            if (pair.right == null) continue;
            Map<String, Object> b = breakingInfo(pair.right);
            if (b == null) continue;
            b.put("by", id(pair.left.state()));
            out.add(b);
        }
        return out;
    }

    private Map<String, Object> breakingInfo(MovementContext a) {
        if (a.data == null || !a.data.contains("BreakingPos")) return null;
        Optional<BlockPos> bp = NbtUtils.readBlockPos(a.data, "BreakingPos");
        if (bp.isEmpty()) return null;
        BlockPos p = bp.get();
        Map<String, Object> m = pos(p);
        m.put("name", id(a.world.getBlockState(p)));
        m.put("progress", a.data.getInt("Progress"));
        return m;
    }

    /** Look at a world block near this computer (offset up to 8 in each axis). */
    @LuaFunction(mainThread = true)
    public final Map<String, Object> inspect(int dx, int dy, int dz) throws LuaException {
        if (Math.abs(dx) > INSPECT_RANGE || Math.abs(dy) > INSPECT_RANGE || Math.abs(dz) > INSPECT_RANGE)
            throw new LuaException("Offset too far (max " + INSPECT_RANGE + ")");
        BlockPos p = BlockPos.containing(computerPos()).offset(dx, dy, dz);
        if (!ctx.world.isLoaded(p)) throw new LuaException("Chunk not loaded");
        Map<String, Object> m = new HashMap<>(VanillaDetailRegistries.BLOCK_IN_WORLD.getDetails(new BlockReference(ctx.world, p)));
        m.put("position", pos(p));
        return m;
    }

    // ---------- storage ----------

    @LuaFunction(mainThread = true)
    public final int size() throws LuaException {
        return items().getSlots();
    }

    /** Like a chest's list(): slot -> {name, count}. Covers every chest/vault/barrel on the contraption. */
    @LuaFunction(mainThread = true)
    public final Map<Integer, Map<String, Object>> list() throws LuaException {
        IItemHandler h = items();
        Map<Integer, Map<String, Object>> out = new HashMap<>();
        for (int i = 0; i < h.getSlots(); i++) {
            ItemStack s = h.getStackInSlot(i);
            if (s.isEmpty()) continue;
            out.put(i + 1, VanillaDetailRegistries.ITEM_STACK.getBasicDetails(s));
        }
        return out;
    }

    @LuaFunction(mainThread = true)
    public final Map<String, Object> getItemDetail(int slot) throws LuaException {
        IItemHandler h = items();
        if (slot < 1 || slot > h.getSlots()) throw new LuaException("Slot out of range (1-" + h.getSlots() + ")");
        ItemStack s = h.getStackInSlot(slot - 1);
        return s.isEmpty() ? null : VanillaDetailRegistries.ITEM_STACK.getDetails(s);
    }

    /** Totals per item id across all storage, plus used/total slots. */
    @LuaFunction(mainThread = true)
    public final Map<String, Object> getStorageSummary() throws LuaException {
        IItemHandler h = items();
        Map<String, Integer> totals = new TreeMap<>();
        int used = 0;
        for (int i = 0; i < h.getSlots(); i++) {
            ItemStack s = h.getStackInSlot(i);
            if (s.isEmpty()) continue;
            used++;
            totals.merge(id(s.getItem()), s.getCount(), Integer::sum);
        }
        Map<String, Object> m = new HashMap<>();
        m.put("slots", h.getSlots());
        m.put("usedSlots", used);
        m.put("items", totals);
        return m;
    }

    /** Fluid tanks on the contraption: list of {name, amount, capacity}. */
    @LuaFunction(mainThread = true)
    public final List<Map<String, Object>> tanks() throws LuaException {
        IFluidHandler h = fluids();
        List<Map<String, Object>> out = new ArrayList<>();
        for (int i = 0; i < h.getTanks(); i++) {
            FluidStack f = h.getFluidInTank(i);
            Map<String, Object> m = new HashMap<>();
            m.put("name", f.isEmpty() ? "minecraft:empty" : BuiltInRegistries.FLUID.getKey(f.getFluid()).toString());
            m.put("amount", f.getAmount());
            m.put("capacity", h.getTankCapacity(i));
            out.add(m);
        }
        return out;
    }

    // ---------- control ----------

    /**
     * Turn actors on or off, like Contraption Controls. setActorsActive(false) stops every drill/saw/etc.;
     * setActorsActive(false, "create:mechanical_drill") stops only drills. The computer and its CC peripherals are never switched off.
     */
    @LuaFunction(mainThread = true)
    public final int setActorsActive(boolean active, Optional<String> itemName) throws LuaException {
        Contraption c = contraption();
        ItemStack filter = ItemStack.EMPTY;
        if (itemName.isPresent() && !itemName.get().isEmpty()) {
            ResourceLocation rl = ResourceLocation.tryParse(itemName.get());
            Item item = rl == null ? null : BuiltInRegistries.ITEM.get(rl);
            if (item == null || item == Items.AIR) throw new LuaException("Unknown item " + itemName.get());
            filter = new ItemStack(item);
        }
        List<ItemStack> disabled = c.getDisabledActors();
        Set<Item> toggledTypes = new LinkedHashSet<>();
        Map<Item, ItemStack> typeStacks = new HashMap<>();
        int changed = 0;
        for (MutablePair<StructureTemplate.StructureBlockInfo, MovementContext> pair : c.getActors()) {
            MovementContext a = pair.right;
            if (a == null) continue;
            MovementBehaviour b = MovementBehaviour.REGISTRY.get(pair.left.state());
            if (b == null) continue;
            ItemStack via = b.canBeDisabledVia(a);
            if (via == null || via.isEmpty() || isComputerCraft(via)) continue;
            if (!filter.isEmpty() && !ContraptionControlsMovement.isSameFilter(filter, via)) continue;
            if (a.disabled == !active) continue;
            a.disabled = !active;
            if (!active) b.onDisabledByControls(a);
            toggledTypes.add(via.getItem());
            typeStacks.putIfAbsent(via.getItem(), via);
            changed++;
        }
        AbstractContraptionEntity e = c.entity;
        for (Item type : toggledTypes) {
            ItemStack stack = typeStacks.get(type);
            disabled.removeIf(s -> !s.isEmpty() && ContraptionControlsMovement.isSameFilter(s, stack));
            if (!active) disabled.add(stack.copy());
            if (e != null)
                PacketDistributor.sendToPlayersTrackingEntity(e, new ContraptionDisableActorPacket(e.getId(), stack, active));
        }
        return changed;
    }

    /** Item ids of actor types that are currently switched off. */
    @LuaFunction(mainThread = true)
    public final List<String> getDisabledActors() throws LuaException {
        List<String> out = new ArrayList<>();
        for (ItemStack s : contraption().getDisabledActors()) out.add(s.isEmpty() ? "*" : id(s.getItem()));
        return out;
    }

    // ---------- minecart ----------

    /** True while the contraption is stalled (by this computer's brake, or by a drill still breaking a block). */
    @LuaFunction(mainThread = true)
    public final boolean isStopped() throws LuaException {
        return entity().isStalled();
    }

    /** True while this computer is holding the brake. */
    @LuaFunction(mainThread = true)
    public final boolean isBraking() throws LuaException {
        contraption();
        return ctx.stall;
    }

    /**
     * Hold the whole contraption in place (true) or let it go (false). Works like a drill that is still mining:
     * minecarts stop on the rail, bearings/pistons/gantries/trains pause. Kept through a server restart.
     */
    @LuaFunction(mainThread = true)
    public final void setStopped(boolean stop) throws LuaException {
        contraption();
        ctx.stall = stop;
    }

    private double cruiseSpeed = 0; // blocks per tick, signed
    private Vec3 cruiseDir = null;

    /**
     * Drive the minecart at a steady speed (blocks per second, max 8; 0 = stop driving and coast).
     * direction (north/south/east/west) is needed when the cart is standing still; otherwise it keeps going the way it moves.
     * A negative speed reverses. Driving pauses while the contraption is stalled (brake on, or a drill still mining).
     */
    @LuaFunction(mainThread = true)
    public final void setCartSpeed(double speed, Optional<String> direction) throws LuaException {
        AbstractMinecart cart = cart();
        double s = Math.max(-8.0, Math.min(8.0, speed)) / 20.0;
        Vec3 dir = null;
        if (direction.isPresent()) {
            Direction d = Direction.byName(direction.get().toLowerCase(Locale.ROOT));
            if (d == null || d.getAxis().isVertical()) throw new LuaException("Direction must be north, south, east or west");
            dir = Vec3.atLowerCornerOf(d.getNormal());
        } else if (s != 0) {
            Vec3 m = cart.getDeltaMovement();
            Vec3 flat = new Vec3(m.x, 0, m.z);
            if (flat.lengthSqr() < 1.0e-6) throw new LuaException("Cart is not moving: give a direction");
            dir = flat.normalize();
        }
        if (s < 0 && dir != null) { dir = dir.scale(-1); s = -s; }
        cruiseSpeed = s;
        cruiseDir = dir;
        if (s > 0) ctx.stall = false;
    }

    /** Current driving speed set by setCartSpeed, in blocks per second (0 = not driving). */
    @LuaFunction(mainThread = true)
    public final double getCartSpeed() {
        return cruiseSpeed * 20.0;
    }

    /** Called every tick from the computer's movement behaviour (server thread). */
    public void tick() {
        if (cruiseSpeed <= 0 || ctx.stall) return;
        Contraption c = ctx.contraption;
        if (c == null || c.entity == null || !c.entity.isAlive() || c.entity.isStalled()) return;
        if (!(c.entity.getVehicle() instanceof AbstractMinecart cart)) return;
        Vec3 m = cart.getDeltaMovement();
        Vec3 flat = new Vec3(m.x, 0, m.z);
        Vec3 dir = flat.lengthSqr() > 1.0e-4 ? flat.normalize() : cruiseDir;
        if (dir == null) return;
        cruiseDir = dir;
        cart.setDeltaMovement(dir.x * cruiseSpeed, m.y, dir.z * cruiseSpeed);
    }

    // ---------- train ----------

    /** Train info if this is a Create train carriage (name, speed, station, schedule state). */
    @LuaFunction(mainThread = true)
    public final Map<String, Object> getTrain() throws LuaException {
        if (!(entity() instanceof CarriageContraptionEntity cce)) throw new LuaException("Not a train");
        Carriage carriage = cce.getCarriage();
        if (carriage == null || carriage.train == null) throw new LuaException("Train not loaded");
        Train t = carriage.train;
        Map<String, Object> m = new HashMap<>();
        m.put("name", t.name.getString());
        m.put("speed", t.speed * 20.0);
        m.put("targetSpeed", t.targetSpeed * 20.0);
        m.put("derailed", t.derailed);
        m.put("carriage", cce.carriageIndex + 1);
        GlobalStation st = t.getCurrentStation();
        if (st != null) m.put("station", st.name);
        if (t.runtime != null) {
            m.put("hasSchedule", t.runtime.getSchedule() != null);
            m.put("paused", t.runtime.paused);
        }
        return m;
    }
}
