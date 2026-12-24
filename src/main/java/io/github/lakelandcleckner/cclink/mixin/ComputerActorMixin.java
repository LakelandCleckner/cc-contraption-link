package io.github.lakelandcleckner.cclink.mixin;

import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import dan200.computercraft.api.peripheral.IPeripheral;
import dan200.computercraft.core.computer.ComputerSide;
import dan200.computercraft.shared.computer.core.ServerComputer;
import io.github.lakelandcleckner.cclink.ContraptionPeripheral;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Gives every CCCCC computer riding a contraption a "contraption_link" peripheral on its top side. */
@Mixin(targets = "com.ccccc.computer.ComputerActor", remap = false)
public abstract class ComputerActorMixin {
    @Shadow private ServerComputer serverComputer;

    @Inject(method = "addPeripherals", at = @At("TAIL"), remap = false)
    private void cclink$addLink(MovementContext ctx, CallbackInfo ci) {
        ServerComputer computer = this.serverComputer;
        if (computer == null) return;
        IPeripheral existing = computer.getPeripheral(ComputerSide.TOP);
        if (existing instanceof ContraptionPeripheral p && p.context() == ctx) return;
        computer.setPeripheral(ComputerSide.TOP, new ContraptionPeripheral(ctx));
    }
}
