package ru.enetoriator.praxis_arcana.mixin;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.enetoriator.praxis_arcana.aspect.AspectTriggerHandler;
import ru.enetoriator.praxis_arcana.modifier.ModModifiers;
import ru.enetoriator.praxis_arcana.modifier.ModifierHelper;

@Mixin(LivingEntity.class)
public abstract class LivingEntityUseMixin {

    @Shadow
    protected ItemStack useItem;

    @Unique
    private @Nullable ItemStack praxisArcana$preservedPotion = null;

    @Unique
    private @Nullable InteractionHand praxisArcana$preservedHand = null;

    @Inject(method = "completeUsingItem", at = @At("HEAD"))
    private void praxisArcana$onCompleteUsingItemHead(CallbackInfo ci) {
        this.praxisArcana$preservedPotion = null;
        this.praxisArcana$preservedHand = null;

        if (!((Object) this instanceof ServerPlayer serverPlayer) || this.useItem.isEmpty()) {
            return;
        }

        // Триггер аспектов за еду и зелья
        AspectTriggerHandler.onItemConsumed(serverPlayer, this.useItem.copy());

        if (serverPlayer.isCreative()) {
            return;
        }

        // Проверяем шанс не потратить выпиваемое зелье
        if (this.useItem.is(Items.POTION) || this.useItem.has(DataComponents.POTION_CONTENTS)) {
            ModifierHelper.StatTotals totals = ModifierHelper.getTotals(serverPlayer, ModModifiers.POTION_PRESERVE_CHANCE);
            double preserveChance = Mth.clamp(totals.flat() + totals.percent(), 0.0, 0.90);

            if (preserveChance > 0.0 && serverPlayer.getRandom().nextDouble() < preserveChance) {
                LivingEntity self = (LivingEntity) (Object) this;
                this.praxisArcana$preservedPotion = this.useItem.copyWithCount(1);
                this.praxisArcana$preservedHand = self.getUsedItemHand();
            }
        }
    }

    @Inject(method = "completeUsingItem", at = @At("RETURN"))
    private void praxisArcana$onCompleteUsingItemReturn(CallbackInfo ci) {
        if (this.praxisArcana$preservedPotion == null || this.praxisArcana$preservedHand == null) {
            return;
        }

        ItemStack savedPotion = this.praxisArcana$preservedPotion;
        InteractionHand hand = this.praxisArcana$preservedHand;
        this.praxisArcana$preservedPotion = null;
        this.praxisArcana$preservedHand = null;

        if (!((Object) this instanceof ServerPlayer serverPlayer)) {
            return;
        }

        ItemStack currentInHand = serverPlayer.getItemInHand(hand);
        if (currentInHand.is(Items.GLASS_BOTTLE) && currentInHand.getCount() == 1) {
            // Заменяем пустую бутылочку обратно на сохранившееся зелье
            serverPlayer.setItemInHand(hand, savedPotion);
        } else {
            // Если зелья были в стаке, убираем выданную пустую бутылочку и возвращаем зелье
            serverPlayer.getInventory().clearOrCountMatchingItems(
                    stack -> stack.is(Items.GLASS_BOTTLE),
                    false,
                    1,
                    serverPlayer.inventoryMenu.getCraftSlots()
            );
            if (currentInHand.isEmpty()) {
                serverPlayer.setItemInHand(hand, savedPotion);
            } else if (!serverPlayer.getInventory().add(savedPotion) && !savedPotion.isEmpty()) {
                ItemEntity drop = new ItemEntity(
                        serverPlayer.level(),
                        serverPlayer.getX(),
                        serverPlayer.getEyeY() - 0.3,
                        serverPlayer.getZ(),
                        savedPotion
                );
                drop.setPickUpDelay(40);
                serverPlayer.level().addFreshEntity(drop);
            }

            serverPlayer.inventoryMenu.sendAllDataToRemote();
            if (serverPlayer.containerMenu != serverPlayer.inventoryMenu) {
                serverPlayer.containerMenu.sendAllDataToRemote();
            }
        }

        ServerLevel level = serverPlayer.level();
        level.playSound(
                null,
                serverPlayer.getX(), serverPlayer.getY(), serverPlayer.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME,
                SoundSource.PLAYERS,
                0.8f,
                1.35f
        );
        level.sendParticles(
                ParticleTypes.WITCH,
                serverPlayer.getX(), serverPlayer.getY() + 1.0, serverPlayer.getZ(),
                10, 0.35, 0.45, 0.35, 0.05
        );
    }
}