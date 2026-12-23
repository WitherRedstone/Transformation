package com.chinaex123.transformation.mixin;

import com.chinaex123.transformation.api.AvoidFelinePlayerGoal;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 给苦力怕与幻翼补上针对猫科形变玩家的避让目标。
 */
@Mixin({Creeper.class, Phantom.class})
public abstract class MobFleeFelineMixin extends Mob {

    /**
     * 供 Mixin 继承 Mob 的构造器。
     *
     * @param entityType 生物实体类型
     * @param level      所在世界
     */
    private MobFleeFelineMixin(EntityType<? extends Mob> entityType, Level level) {
        super(entityType, level);
    }

    /**
     * 在生物注册完原版目标后追加猫科避让。
     *
     * @param ci 注入回调
     */
    @Inject(method = "registerGoals", at = @At("TAIL"))
    private void transformation$addFelineAvoidGoal(CallbackInfo ci) {
        Mob mob = (Mob) (Object) this;
        float range = mob instanceof Phantom ? 16.0F : 6.0F;
        this.goalSelector.addGoal(2, new AvoidFelinePlayerGoal(mob, range, 1.2D));
    }
}
