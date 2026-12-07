package com.miophas.singularity_iteration.common.client;

import net.minecraft.client.renderer.RenderPipelines;
import com.miophas.singularity_iteration.common.block.build.mio_icif_block_foam;
import com.miophas.singularity_iteration.common.Singularity_Iteration;
import com.miophas.singularity_iteration.core.api.tool.ToggleableElectricTool;
import com.miophas.singularity_iteration.common.client.screen.mio_icif_gui_armor_features;
import com.miophas.singularity_iteration.common.client.checker.mio_icif_checker_renderer;
import com.miophas.singularity_iteration.common.client.tank.mio_icif_tank_renderer;
import com.mojang.blaze3d.platform.InputConstants;

import com.miophas.singularity_iteration.common.network.KeyboardStatePacket;
import com.miophas.singularity_iteration.common.network.ToolTogglePacket;
import com.miophas.singularity_iteration.common.network.mio_icif_KeyboardManager;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * 客户端事件处理器
 * 处理按键输入、泡沫遮挡叠加层等客户端事件
 *
 * IC2RIn120原版架构：
 * - 每tick检测按键状态，通过KeyboardStatePacket同步到服务端
 * - 服务端存储玩家按键状态，在inventoryTick中直接使用
 */
@EventBusSubscriber(modid = Singularity_Iteration.MOD_ID, value = Dist.CLIENT)
@SuppressWarnings("null")
public class mio_icif_ClientEvents {

    // K键 - 按下时通过独立模式请求切换，不能复用安全按键位
    public static KeyMapping JETPACK_MODE_KEY;

    // G键 - 切换电力工具开关
    public static KeyMapping TOOL_TOGGLE_KEY;

    // IC2RIn120原版：Boost键（对应IC2的boostKey，默认左Control）
    public static KeyMapping BOOST_KEY;

    // H键 - 打开装备特性管理GUI
    public static KeyMapping ARMOR_FEATURES_KEY;

    // 防呆按键（默认右Alt）- 取出高压升级时需要按住
    public static KeyMapping SAFETY_KEY;

    /** 0.1.11.230: ticks the panel key has been held (a tap opens the panel, a hold shows the detail view). */
    private static int armorHold;
    public static final int ARMOR_TAP_TICKS = 5;

    /** 0.1.11.230: true while the panel key is held long enough for the detail view. */
    public static boolean armorFeaturesHeld() { return armorHold >= ARMOR_TAP_TICKS; }

    // 泡沫遮挡叠加层纹理（类似南瓜头效果）
    private static final Identifier FOAM_OVERLAY_TEXTURE = Identifier.fromNamespaceAndPath(
        Singularity_Iteration.MOD_ID, "textures/misc/foam_overlay.png"
    );

    // 泡沫叠加层淡出计时器（离开泡沫后渐隐）
    private static int foamOverlayFade = 0;
    private static final int FOAM_FADE_TICKS = 10; // 0.5秒淡出

    // IC2RIn120原版：按键状态同步
    public static final KeyMapping.Category KEY_CATEGORY = new KeyMapping.Category(
        Identifier.fromNamespaceAndPath(Singularity_Iteration.MOD_ID, "controls"));

    private static int lastKeyState = -1;
    private static Player lastInputPlayer;
    private static boolean modeKeyWasDown;

    /**
     * 注册按键映射
     */
    @SubscribeEvent
    public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.registerCategory(KEY_CATEGORY);
        // 0.1.11.230 (key consolidation): unbound by default; the command wheel's gear fan switches the mode
        JETPACK_MODE_KEY = new KeyMapping(
            "key.siteration.jetpack_mode",
            net.neoforged.neoforge.client.settings.KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            InputConstants.UNKNOWN.getValue(),
            KEY_CATEGORY
        );
        event.register(JETPACK_MODE_KEY);

        // 0.1.10.2: G is shared with the quantum command wheel by context (see SharedGKeyContext)
        TOOL_TOGGLE_KEY = new KeyMapping(
            "key.siteration.tool_toggle",
            com.miophas.singularity_iteration.common.client.input.SharedGKeyContext.INSTANCE,
            com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_G,
            KEY_CATEGORY
        );
        event.register(TOOL_TOGGLE_KEY);

        // IC2RIn120原版：Boost键（对应IC2的boostKey，默认左Control）
        // 0.1.11.230: unbound by default (it was left Control, the sprint key's default): the sprint key boosts as well
        BOOST_KEY = new KeyMapping(
            "key.siteration.boost",
            net.neoforged.neoforge.client.settings.KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            InputConstants.UNKNOWN.getValue(),
            KEY_CATEGORY
        );
        event.register(BOOST_KEY);

        // H键 - 打开装备特性管理GUI（默认左Alt）
        // 0.1.11.230: a tap opens the panel, a hold shows the suit's detail view (the detail key is unbound by default)
        ARMOR_FEATURES_KEY = new KeyMapping(
            "key.siteration.armor_features",
            net.neoforged.neoforge.client.settings.KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_LEFT_ALT,
            KEY_CATEGORY
        );
        event.register(ARMOR_FEATURES_KEY);

        // 防呆按键（默认右Alt）- 取出高压升级时需要按住
        SAFETY_KEY = new KeyMapping(
            "key.siteration.safety",
            GLFW.GLFW_KEY_RIGHT_ALT,
            KEY_CATEGORY
        );
        event.register(SAFETY_KEY);
    }

    /**
     * 客户端tick 事件 - 处理按键输入和泡沫叠加层淡出
     *
     * IC2RIn120原版：每tick发送按键状态到服务端
     * 对应KeyboardClient.sendKeyUpdate()
     */
    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;

        if (player != lastInputPlayer) {
            com.miophas.singularity_iteration.core.prefab.flight.JetpackKeyHandler.clearClientStates();
            lastInputPlayer = player;
            lastKeyState = -1;
            modeKeyWasDown = false;
            foamOverlayFade = 0;
        }
        if (player == null) return;

        boolean modeDown = JETPACK_MODE_KEY != null && JETPACK_MODE_KEY.isDown();
        if (modeDown && !modeKeyWasDown && minecraft.screen == null) {
            com.miophas.singularity_iteration.common.network.mio_icif_Network.sendJetpackModeSwitch();
        }
        modeKeyWasDown = modeDown;

        // 泡沫叠加层淡出计时
        if (foamOverlayFade > 0) {
            foamOverlayFade--;
        }

        // 检查是否按下 G 键
        if (TOOL_TOGGLE_KEY != null && TOOL_TOGGLE_KEY.consumeClick()) {
            ItemStack mainHand = player.getMainHandItem();
            ItemStack offHand = player.getOffhandItem();
            if (mainHand.getItem() instanceof ToggleableElectricTool || offHand.getItem() instanceof ToggleableElectricTool) {
                ClientPacketDistributor.sendToServer(new ToolTogglePacket());
            }
        }

        // 检测装备特性管理GUI按键
        // 0.1.11.230 (key consolidation): a tap (released within ARMOR_TAP_TICKS) opens the panel, a hold shows the detail view
        if (ARMOR_FEATURES_KEY != null) {
            while (ARMOR_FEATURES_KEY.consumeClick()) { }
            boolean down = ARMOR_FEATURES_KEY.isDown() && minecraft.screen == null;
            if (down) armorHold++;
            else {
                if (armorHold > 0 && armorHold < ARMOR_TAP_TICKS && minecraft.screen == null) minecraft.setScreen(new mio_icif_gui_armor_features());
                armorHold = 0;
            }
        }

        // IC2RIn120原版：发送按键状态到服务端
        sendKeyStateUpdate(player);

        // 充电座粒子特效
        spawnChargerParticles(minecraft);
    }

    /**
     * IC2RIn120原版：发送按键状态到服务端
     * 对应KeyboardClient.sendKeyUpdate()
     *
     * 检测以下按键：
     * - 跳跃键（空格）
     * - Boost键（左Control）
     * - 前进键（W）
     * - 疾跑（左Shift）
     */
    private static void sendKeyStateUpdate(Player player) {
        Minecraft mc = Minecraft.getInstance();
        int currentKeyState = 0;

        if (mc.screen == null) {
            // 检测跳跃键（空格）- 对应IC2 Key.jump
            if (mc.options.keyJump.isDown()) {
                currentKeyState |= 1 << 0;
            }

            // 检测Boost键 对应IC2 Key.boost（0.1.11.230：疾跑键同样算加速）
            if (BOOST_KEY != null && BOOST_KEY.isDown() || mc.options.keySprint.isDown()) {
                currentKeyState |= 1 << 1;
            }

            // 检测前进键（W） 对应IC2 Key.forward
            if (mc.options.keyUp.isDown()) {
                currentKeyState |= 1 << 2;
            }

            // 检测疾跑键（左Shift） 对应IC2 Key.sneak
            if (mc.options.keyShift.isDown()) {
                currentKeyState |= 1 << 3;
            }
        }

        // 检测防呆按键（默认右Alt）- 使用GLFW直接检测，确保GUI打开时也能工作
        boolean safetyDown = isSafetyKeyDown();
        if (safetyDown) {
            currentKeyState |= 1 << mio_icif_KeyboardManager.KEY_SAFETY;
        }

        if (currentKeyState != lastKeyState) {
            mio_icif_KeyboardManager.processKeyUpdate(player, currentKeyState);
            lastKeyState = currentKeyState;
            ClientPacketDistributor.sendToServer(new KeyboardStatePacket(currentKeyState));
        }
    }

    /** Physical configured input remains available while a menu consumes KeyMapping updates. */
    public static boolean isSafetyKeyDown() {
        if (SAFETY_KEY == null || SAFETY_KEY.isUnbound()) return false;
        if (!SAFETY_KEY.getKeyModifier().isActive(null)) return false;
        long window = Minecraft.getInstance().getWindow().handle();
        InputConstants.Key key = SAFETY_KEY.getKey();
        if (key.getType() == InputConstants.Type.MOUSE) {
            return GLFW.glfwGetMouseButton(window, key.getValue()) == GLFW.GLFW_PRESS;
        }
        if (key.getType() == InputConstants.Type.KEYSYM) {
            if (key.getValue() == GLFW.GLFW_KEY_RIGHT_ALT) {
                // Preserve the existing default's left/right Alt behavior.
                return GLFW.glfwGetKey(window, GLFW.GLFW_KEY_RIGHT_ALT) == GLFW.GLFW_PRESS
                        || GLFW.glfwGetKey(window, GLFW.GLFW_KEY_LEFT_ALT) == GLFW.GLFW_PRESS;
            }
            return GLFW.glfwGetKey(window, key.getValue()) == GLFW.GLFW_PRESS;
        }
        // GLFW cannot poll unknown scan codes; retain ordinary mapping events for those keys.
        return SAFETY_KEY.isDown();
    }

    /**
     * 渲染GUI事件 - 处理电压检测器的显示和泡沫遮挡叠加层
     */
    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        mio_icif_checker_renderer.onRenderGui(event);

        mio_icif_tank_renderer.onRenderGui(event);

        renderItemHudInfo(event);

        renderFoamOverlay(event);
    }

    /**
     * 渲染手持物品的 HUD 信息（IItemHudInfo / IItemHudBarProvider）
     */
    private static void renderItemHudInfo(RenderGuiEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if (player == null) return;

        ItemStack heldItem = player.getMainHandItem();
        if (heldItem.isEmpty()) return;

        if (heldItem.getItem() instanceof com.miophas.singularity_iteration.core.api.util.IItemHudInfo hudInfo) {
            GuiGraphicsExtractor gui = event.getGuiGraphics();
            int screenWidth = minecraft.getWindow().getGuiScaledWidth();
            int screenHeight = minecraft.getWindow().getGuiScaledHeight();

            boolean extended = net.minecraft.client.Minecraft.getInstance().hasShiftDown();
            java.util.List<String> lines = hudInfo.getHudInfo(heldItem, extended);
            int y = screenHeight / 2 + 10;
            for (String line : lines) {
                int x = screenWidth / 2 - minecraft.font.width(line) / 2;
                gui.text(minecraft.font, line, x, y, 0xFFFFFFFF);
                y += 10;
            }

            if (heldItem.getItem() instanceof com.miophas.singularity_iteration.core.api.util.IItemHudInfo.IItemHudBarProvider barProvider) {
                int barWidth = 80;
                int barHeight = 5;
                int barX = screenWidth / 2 - barWidth / 2;
                int percent = barProvider.getBarPercent(heldItem);
                gui.fill(barX, y, barX + barWidth, y + barHeight, 0xFF333333);
                gui.fill(barX, y, barX + barWidth * percent / 100, y + barHeight, 0xFF00FF00);
            }
        }
    }

    /**
     * 渲染泡沫遮挡叠加层（类似南瓜头效果）
     * 当玩家头部在泡沫方块内时，屏幕被泡沫遮挡
     * 离开泡沫后有0.5秒淡出效果
     */
    private static void renderFoamOverlay(RenderGuiEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if (player == null || minecraft.level == null) return;

        // 检查玩家头部位置是否在泡沫方块内
        double eyeY = player.getY() + player.getEyeHeight();
        BlockPos eyePos = BlockPos.containing(player.getX(), eyeY, player.getZ());
        BlockState eyeState = minecraft.level.getBlockState(eyePos);

        boolean inFoam = eyeState.getBlock() instanceof mio_icif_block_foam;

        if (inFoam) {
            foamOverlayFade = FOAM_FADE_TICKS;
        }

        // 只有在泡沫中或淡出期间才渲染
        if (foamOverlayFade <= 0) return;

        // 计算透明度（淡出时逐渐降低）
        float alpha = inFoam ? 1.0F : (float) foamOverlayFade / FOAM_FADE_TICKS;

        GuiGraphicsExtractor guiGraphics = event.getGuiGraphics();
        int screenWidth = minecraft.getWindow().getGuiScaledWidth();
        int screenHeight = minecraft.getWindow().getGuiScaledHeight();

        // 渲染泡沫遮挡叠加层
        guiGraphics.blit(RenderPipelines.GUI_TEXTURED, FOAM_OVERLAY_TEXTURE, 0, 0, 0, 0, screenWidth, screenHeight, 256, 256, net.minecraft.util.ARGB.white(alpha));
    }

    private static final int CHARGE_PARTICLE_COLOR = 0x3333FF;
    private static final net.minecraft.core.particles.DustParticleOptions CHARGE_EFFECT =
        new net.minecraft.core.particles.DustParticleOptions(CHARGE_PARTICLE_COLOR, 1.0F);

    private static void spawnChargerParticles(Minecraft minecraft) {
        if (minecraft.level == null) return;
        net.minecraft.world.level.Level level = minecraft.level;
        net.minecraft.util.RandomSource rnd = level.getRandom();

        if (rnd.nextInt(8) != 0) return;

        Player player = minecraft.player;
        if (player == null) return;

        int playerChunkX = player.blockPosition().getX() >> 4;
        int playerChunkZ = player.blockPosition().getZ() >> 4;

        for (int cx = playerChunkX - 2; cx <= playerChunkX + 2; cx++) {
            for (int cz = playerChunkZ - 2; cz <= playerChunkZ + 2; cz++) {
                net.minecraft.world.level.chunk.LevelChunk chunk = level.getChunk(cx, cz);
                for (net.minecraft.world.level.block.entity.BlockEntity be : chunk.getBlockEntities().values()) {
                    if (be.getBlockState().getBlock() instanceof com.miophas.singularity_iteration.core.api.block.IChargepadBlock chargepad) {
                        BlockPos bePos = be.getBlockPos();
                        BlockState beState = be.getBlockState();

                        if (chargepad.isCharging(beState)) {
                            for (int particles = 20; particles > 0; particles--) {
                                double x = bePos.getX() + rnd.nextFloat();
                                double y = bePos.getY() + 0.9D + rnd.nextFloat();
                                double z = bePos.getZ() + rnd.nextFloat();
                                level.addParticle(CHARGE_EFFECT, x, y, z, 0.0D, 0.1D, 0.0D);
                            }
                        }
                    }
                }
            }
        }
    }
}
