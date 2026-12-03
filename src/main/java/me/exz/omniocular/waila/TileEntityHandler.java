package me.exz.omniocular.waila;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

import mcp.mobius.waila.api.IWailaConfigHandler;
import mcp.mobius.waila.api.IWailaDataAccessor;
import mcp.mobius.waila.api.IWailaDataProvider;
import mcp.mobius.waila.api.IWailaRegistrar;
import me.exz.omniocular.IScript;
import me.exz.omniocular.config.Config;
import me.exz.omniocular.handler.XMLConfigHandler;
import me.exz.omniocular.util.GTCompat;
import me.exz.omniocular.util.LogHelper;

public class TileEntityHandler implements IWailaDataProvider {

    @SuppressWarnings("UnusedDeclaration")
    public static void callbackRegister(IWailaRegistrar registrar) {
        TileEntityHandler instance = new TileEntityHandler();
        registrar.registerBodyProvider(instance, Block.class);
        registrar.registerNBTProvider(instance, Block.class);
        // for (Object o : TileEntity.nameToClassMap.entrySet()) {
        // Map.Entry entry = (Map.Entry) o;
        // String key = (String) entry.getKey();
        // Boolean isBlackListed = false;
        // for (String blackItem : Reference.blackList) {
        // if (key.equals(blackItem)) {
        // isBlackListed = true;
        // break;
        // }
        // }
        // if (!isBlackListed) {
        // registrar.registerBodyProvider(instance, (Class) entry.getValue());
        // registrar.registerNBTProvider(instance, (Class) entry.getValue());
        // }
        // }
    }

    @Override
    public ItemStack getWailaStack(IWailaDataAccessor accessor, IWailaConfigHandler config) {
        return null;
    }

    @Override
    public List<String> getWailaHead(ItemStack itemStack, List<String> currenttip, IWailaDataAccessor accessor,
        IWailaConfigHandler config) {
        return currenttip;
    }

    private int lastItemStackHash;
    private List<String> lastTps;
    private long lastTick;
    private static final List<String> EMPTY_LIST = new ArrayList<>();

    @Override
    public List<String> getWailaBody(ItemStack itemStack, List<String> currenttip, IWailaDataAccessor accessor,
        IWailaConfigHandler config) {
        if (!Config.enableTileEntityInfo
            || Config.blackTileEntity.contains(accessor.getBlockID() << 16 | itemStack.getItemDamage()))
            return currenttip;

        Item item = itemStack.getItem();
        int hashCode = item == null ? 0 : item.hashCode();
        long currentTick = accessor.getWorld()
            .getTotalWorldTime();

        if (hashCode != lastItemStackHash || currentTick - lastTick > 10) {
            lastTick = currentTick;
            lastItemStackHash = hashCode;
            NBTTagCompound n = accessor.getNBTData();
            if (n != null) {
                lastTps = PluginEngine
                    .getWailaBody(IScript.Type.TileEntity, n, n.getString("id"), accessor.getPlayer());
                lastTps.addAll(
                    JSEngine.getBody(XMLConfigHandler.tileEntityPattern, n, n.getString("id"), accessor.getPlayer()));
            } else lastTps = EMPTY_LIST;
        }

        currenttip.addAll(lastTps);
        return currenttip;
    }

    @Override
    public List<String> getWailaTail(ItemStack itemStack, List<String> currenttip, IWailaDataAccessor accessor,
        IWailaConfigHandler config) {
        return currenttip;
    }

    private static final Set<String> oversized = new HashSet<>();
    private static final Set<String> logged = new HashSet<>();

    @Override
    public NBTTagCompound getNBTData(EntityPlayerMP player, TileEntity te, NBTTagCompound tag, World world, int x,
        int y, int z) {
        if (te != null) {
            te.writeToNBT(tag);
            GTCompat.appendInfo(te, tag);
            shrink(te, tag);
        }
        return tag;
    }

    private static void shrink(TileEntity te, NBTTagCompound tag) {
        try {
            String cls = te.getClass()
                .getName();
            if (oversized.contains(cls)) {
                stripOutputs(tag);
                return;
            }

            int total = nbtSize(tag);
            if (!logged.contains(cls)) {
                logged.add(cls);
                LogHelper.info("[OOU] NBT " + total + " bytes @ " + cls);
            }
            if (total <= 24000) return;

            StringBuilder sb = new StringBuilder("[OOU] oversize " + total + " @ " + cls + " |");
            for (String key : new ArrayList<>(tag.func_150296_c())) {
                NBTTagCompound single = new NBTTagCompound();
                single.setTag(key, tag.getTag(key));
                sb.append(' ')
                    .append(key)
                    .append('=')
                    .append(nbtSize(single));
            }
            LogHelper.info(sb.toString());

            stripOutputs(tag);
            oversized.add(cls);
            LogHelper.info("[OOU] after strip: " + nbtSize(tag) + " bytes");
        } catch (Throwable ignored) {}
    }

    private static void stripOutputs(NBTTagCompound tag) {
        for (String key : new ArrayList<>(tag.func_150296_c())) {
            if (key.startsWith("mOutputItem") || key.startsWith("mOutputFluids")) tag.removeTag(key);
        }
    }

    private static int nbtSize(NBTTagCompound tag) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            CompressedStreamTools.write(tag, new DataOutputStream(out));
            return out.size();
        } catch (Throwable t) {
            return 0;
        }
    }
}
