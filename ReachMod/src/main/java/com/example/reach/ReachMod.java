package com.example.reach;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraftforge.client.ClientCommandHandler;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;

import java.util.List;

@Mod(modid = ReachMod.MODID, name = "Reach Mod", version = "1.1",
        acceptedMinecraftVersions = "[1.8.9]", acceptableRemoteVersions = "*")
public class ReachMod {
    public static final String MODID = "reachmod";

    // Vanilla reach is 3.0. Vanilla servers reject hits beyond ~6 blocks.
    public static double reach = 4.5;
    // Extra size (in blocks) added to every side of target hitboxes. Vanilla is 0.1 for most entities.
    public static double hitboxExpand = 0.1;
    public static boolean enabled = true;

    private final Minecraft mc = Minecraft.getMinecraft();
    private KeyBinding toggleKey;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        toggleKey = new KeyBinding("Toggle Reach", Keyboard.KEY_R, "Reach Mod");
        ClientRegistry.registerKeyBinding(toggleKey);
        MinecraftForge.EVENT_BUS.register(this);
        ClientCommandHandler.instance.registerCommand(new ReachCommand());
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        while (toggleKey.isPressed()) {
            enabled = !enabled;
            if (mc.thePlayer != null) {
                mc.thePlayer.addChatMessage(new ChatComponentText(
                        "[Reach] " + (enabled ? "ON (" + reach + ", hitbox +" + hitboxExpand + ")" : "OFF")));
            }
        }
    }

    @SubscribeEvent
    public void onMouse(MouseEvent event) {
        if (!enabled || event.button != 0 || !event.buttonstate) return;
        if (mc.thePlayer == null || mc.theWorld == null || mc.currentScreen != null) return;

        // If vanilla already targets an entity, let it handle the click.
        if (mc.objectMouseOver != null
                && mc.objectMouseOver.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY) {
            return;
        }

        EntityPlayer player = mc.thePlayer;
        Vec3 eyes = player.getPositionEyes(1.0F);
        Vec3 look = player.getLook(1.0F);
        Vec3 end = eyes.addVector(look.xCoord * reach, look.yCoord * reach, look.zCoord * reach);

        // Don't hit through walls.
        MovingObjectPosition blockHit = mc.theWorld.rayTraceBlocks(eyes, end, false, true, false);
        double best = blockHit != null ? blockHit.hitVec.distanceTo(eyes) : reach;

        AxisAlignedBB search = player.getEntityBoundingBox()
                .addCoord(look.xCoord * reach, look.yCoord * reach, look.zCoord * reach)
                .expand(1.0 + hitboxExpand, 1.0 + hitboxExpand, 1.0 + hitboxExpand);
        List<Entity> entities = mc.theWorld.getEntitiesWithinAABBExcludingEntity(player, search);

        Entity target = null;
        for (Entity e : entities) {
            if (!e.canBeCollidedWith()) continue;
            double border = e.getCollisionBorderSize() + hitboxExpand;
            AxisAlignedBB box = e.getEntityBoundingBox().expand(border, border, border);
            MovingObjectPosition hit = box.calculateIntercept(eyes, end);
            if (box.isVecInside(eyes)) {
                if (best >= 0.0) { target = e; best = 0.0; }
            } else if (hit != null) {
                double d = eyes.distanceTo(hit.hitVec);
                if (d < best) { target = e; best = d; }
            }
        }

        if (target != null) {
            player.swingItem();
            mc.playerController.attackEntity(player, target);
            event.setCanceled(true);
        }
    }

    public static class ReachCommand extends CommandBase {
        @Override public String getCommandName() { return "reach"; }
        @Override public String getCommandUsage(ICommandSender s) {
            return "/reach <3.0-6.0 | on | off | hitbox <0.0-1.0>>";
        }
        @Override public int getRequiredPermissionLevel() { return 0; }
        @Override public boolean canCommandSenderUseCommand(ICommandSender s) { return true; }

        @Override
        public void processCommand(ICommandSender sender, String[] args) {
            if (args.length == 0) {
                say(sender, (enabled ? "ON" : "OFF") + " | reach " + reach + " | hitbox +" + hitboxExpand);
                say(sender, getCommandUsage(sender));
                return;
            }
            if (args[0].equalsIgnoreCase("on")) { enabled = true; say(sender, "ON"); return; }
            if (args[0].equalsIgnoreCase("off")) { enabled = false; say(sender, "OFF"); return; }
            try {
                if (args[0].equalsIgnoreCase("hitbox") && args.length > 1) {
                    hitboxExpand = Math.max(0.0, Math.min(1.0, Double.parseDouble(args[1])));
                    say(sender, "Hitbox expansion set to +" + hitboxExpand);
                } else {
                    reach = Math.max(3.0, Math.min(6.0, Double.parseDouble(args[0])));
                    enabled = true;
                    say(sender, "Reach set to " + reach);
                }
            } catch (NumberFormatException ex) {
                say(sender, "Usage: " + getCommandUsage(sender));
            }
        }

        private void say(ICommandSender s, String msg) {
            s.addChatMessage(new ChatComponentText("[Reach] " + msg));
        }
    }
}
