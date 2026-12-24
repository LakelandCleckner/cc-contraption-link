package io.github.lakelandcleckner.cclink.mixin;

import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import dan200.computercraft.shared.computer.core.ServerComputer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps the riding computer's world position up to date (CCCCC leaves it at 0,0,0). */
@Mixin(targets = "com.ccccc.computer.ComputerMovementBehaviour", remap = false)
public abstract class ComputerMovementBehaviourMixin {
    @Inject(method = "tick", at = @At("TAIL"), remap = false)
    private void cclink$updatePos(MovementContext ctx, CallbackInfo ci) {
        if (!(ctx.world instanceof ServerLevel level) || ctx.position == null) return;
        if (!(ctx.temporaryData instanceof com.ccccc.computer.ComputerActor actor)) return;
        ServerComputer sc = actor.getServerComputer();
        if (sc == null) return;
        BlockPos pos = BlockPos.containing(ctx.position);
        if (!pos.equals(sc.getPosition()) || sc.getLevel() != level) sc.setPosition(level, pos);
        if (sc.getPeripheral(dan200.computercraft.core.computer.ComputerSide.TOP) instanceof io.github.lakelandcleckner.cclink.ContraptionPeripheral link) link.tick();
    }

    /** Contraption Controls set to "all" would otherwise stop ticking the computer and it would shut down. */
    public boolean mustTickWhileDisabled() {
        return true;
    }
}
