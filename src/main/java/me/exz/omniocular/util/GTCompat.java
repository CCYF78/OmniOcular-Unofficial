package me.exz.omniocular.util;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidStack;

public final class GTCompat {

    private static volatile boolean initialized = false;

    private static Class<?> IGregTechTileEntity;
    private static Class<?> IGregTechDeviceInformation;
    private static Method getMetaTileEntity;
    private static Method isGivingInformation;
    private static Method getInfoData;
    private static Method getExtraInfoData;
    private static Method getInfoMap;
    private static Method decode;

    private GTCompat() {}

    private static void init() {
        if (initialized) return;
        synchronized (GTCompat.class) {
            if (initialized) return;
            ClassLoader loader = GTCompat.class.getClassLoader();
            IGregTechTileEntity = find(loader, "gregtech.api.interfaces.tileentity.IGregTechTileEntity");
            IGregTechDeviceInformation = find(loader, "gregtech.api.interfaces.tileentity.IGregTechDeviceInformation");

            if (IGregTechTileEntity != null) {
                getMetaTileEntity = findMethod(IGregTechTileEntity, "getMetaTileEntity");
            }
            if (IGregTechDeviceInformation != null) {
                isGivingInformation = findMethod(IGregTechDeviceInformation, "isGivingInformation");
                getInfoData = findMethod(IGregTechDeviceInformation, "getInfoData");
                getExtraInfoData = findMethod(IGregTechDeviceInformation, "getExtraInfoData", List.class);
                getInfoMap = findMethod(IGregTechDeviceInformation, "getInfoMap");
                decode = findMethod(IGregTechDeviceInformation, "decode", String.class);
            }
            initialized = true;
        }
    }

    /**
     * 若该方块实体是 GT 机器，则把设备信息注入到 tag 中。
     */
    public static void appendInfo(TileEntity te, NBTTagCompound tag) {
        init();
        if (te == null || tag == null
            || IGregTechTileEntity == null
            || IGregTechDeviceInformation == null
            || getMetaTileEntity == null) {
            return;
        }
        try {
            if (!IGregTechTileEntity.isInstance(te)) return;

            Object mte = getMetaTileEntity.invoke(te);
            if (mte == null || !IGregTechDeviceInformation.isInstance(mte)) return;

            // isGivingInformation 是可选能力；调用失败或返回 false 时跳过
            if (isGivingInformation != null) {
                Object giving = isGivingInformation.invoke(mte);
                if (Boolean.FALSE.equals(giving)) return;
            }

            NBTTagList list = new NBTTagList();
            if (getInfoData != null) {
                Object data = getInfoData.invoke(mte);
                if (data instanceof String[]) {
                    for (String line : (String[]) data) {
                        if (line != null) list.appendTag(new NBTTagString(line));
                    }
                }
            }
            if (getExtraInfoData != null) {
                List<String> extra = new ArrayList<>();
                getExtraInfoData.invoke(mte, extra);
                for (String line : extra) {
                    if (line != null) list.appendTag(new NBTTagString(line));
                }
            }
            if (list.tagCount() > 0) tag.setTag("ooInfo", list);

            if (getInfoMap != null) {
                Object map = getInfoMap.invoke(mte);
                if (map instanceof Map) {
                    NBTTagCompound mapTag = new NBTTagCompound();
                    for (Map.Entry<?, ?> entry : ((Map<?, ?>) map).entrySet()) {
                        if (entry.getKey() instanceof String && entry.getValue() instanceof String) {
                            mapTag.setString((String) entry.getKey(), (String) entry.getValue());
                        }
                    }
                    if (!mapTag.hasNoTags()) tag.setTag("ooInfoMap", mapTag);
                }
            }
            tag.setBoolean("ooInfoDecodable", decode != null);

            appendAntimatterForge(mte, tag);
            appendLatexInfo(mte, tag);
            appendQFTInfo(mte, tag);
            appendExoFoundryInfo(mte, tag);
            appendForgeInfo(mte, tag);
            appendModuleInputs(mte, tag);
            appendBeamlineInfo(mte, tag);
            appendBECDiodeInfo(mte, tag);
            appendBECAssemblerInfo(mte, tag);
            appendBECIONodeInfo(mte, tag);
        } catch (Throwable ignored) {}
    }

    private static final String EXO_CLASS = "gregtech.common.tileentities.machines.multi.foundry.MTEExoFoundry";

    private static volatile boolean exoReady = false;
    private static Field exoData;
    private static Field exoSpd;
    private static Field exoEu;
    private static Field exoPar;
    private static Field exoOc;
    private static Field exoEnt;

    private static void appendExoFoundryInfo(Object mte, NBTTagCompound tag) {
        try {
            if (!EXO_CLASS.equals(
                mte.getClass()
                    .getName()))
                return;
            if (!exoReady) exoReady = initExo(mte);

            Object fd = exoData.get(mte);
            if (fd == null) return;
            if (exoSpd != null) tag.setFloat("ooFoundrySpd", exoSpd.getFloat(fd));
            if (exoEu != null) tag.setFloat("ooFoundryEu", exoEu.getFloat(fd));
            if (exoPar != null) tag.setFloat("ooFoundryPar", exoPar.getFloat(fd));
            if (exoOc != null) tag.setFloat("ooFoundryOc", exoOc.getFloat(fd));
            if (exoEnt != null) {
                Object ent = exoEnt.get(fd);
                if (ent instanceof String) tag.setString("ooFoundryEnt", (String) ent);
            }
        } catch (Throwable ignored) {}
    }

    private static boolean initExo(Object mte) {
        try {
            exoData = findFieldUp(mte.getClass(), "foundryData");
            if (exoData == null) return false;
            Object fd = exoData.get(mte);
            if (fd == null) return false;
            Class<?> fc = fd.getClass();
            exoSpd = findFieldUp(fc, "speedModifierAdj");
            exoEu = findFieldUp(fc, "euEffAdj");
            exoPar = findFieldUp(fc, "parallelScaleAdj");
            exoOc = findFieldUp(fc, "ocFactorAdditive");
            exoEnt = findFieldUp(fc, "entropySuffix");
            return exoSpd != null && exoEu != null && exoPar != null && exoOc != null;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static void appendLatexInfo(Object mte, NBTTagCompound tag) {
        try {
            Class<?> cls = mte.getClass();
            if (!"gregtech.common.tileentities.machines.multi.MTELatex".equals(cls.getName())) return;

            Field tierField = cls.getDeclaredField("itemPipeTier");
            tierField.setAccessible(true);
            tag.setInteger("ooLatexPipe", tierField.getInt(mte));
        } catch (Throwable ignored) {}
    }

    private static final String QFT_CLASS = "gtPlusPlus.xmod.gregtech.common.tileentities.machines.multi.production."
        + "MTEQuantumForceTransformer";

    private static volatile boolean qftReady = false;
    private static volatile boolean qftCircuitBroken = false;
    private static Field qftFocus;
    private static Field qftCraft;
    private static Field qftLogic;
    private static Field qftRecipe;
    private static Field qftOut;
    private static Field qftFluidOut;
    private static Field qftChances;
    private static Method qftCircuit;

    private static void appendQFTInfo(Object mte, NBTTagCompound tag) {
        try {
            if (!QFT_CLASS.equals(
                mte.getClass()
                    .getName()))
                return;
            if (!qftReady) qftReady = initQFT(mte);

            if (qftFocus != null) tag.setInteger("ooQFTFocus", qftFocus.getInt(mte));
            if (qftCraft != null) tag.setInteger("ooQFTCraft", qftCraft.getInt(mte));
            if (!qftReady) return;

            Object logic = qftLogic.get(mte);
            if (logic == null) return;
            Object recipe = qftRecipe.get(logic);
            if (recipe == null) return;
            ItemStack[] items = (ItemStack[]) qftOut.get(recipe);
            FluidStack[] fluids = (FluidStack[]) qftFluidOut.get(recipe);
            int total = items.length + (fluids == null ? 0 : fluids.length);

            int circuit = -1;
            if (!qftCircuitBroken) {
                try {
                    circuit = (Integer) qftCircuit.invoke(logic);
                } catch (Throwable ignored) {
                    qftCircuitBroken = true;
                }
            }
            if (circuit < 0 && qftChances != null && tag.getBoolean("doNeptunium")) {
                try {
                    int[] chances = (int[]) qftChances.get(logic);
                    if (chances != null && chances.length == total) {
                        int best = 0;
                        for (int i = 1; i < chances.length; i++) {
                            if (chances[i] > chances[best]) best = i;
                        }
                        if (chances[best] > 0) circuit = best;
                    }
                } catch (Throwable ignored) {}
            }
            if (circuit < 0 || circuit >= total) return;

            tag.setInteger("ooQFTOutIdx", circuit + 1);
            if (circuit < items.length) {
                ItemStack stack = items[circuit];
                if (stack == null) return;
                tag.setTag("ooQFTItem", stack.writeToNBT(new NBTTagCompound()));
            } else {
                int fi = circuit - items.length;
                if (fluids != null && fi >= 0 && fi < fluids.length && fluids[fi] != null) {
                    tag.setString(
                        "ooQFTFluid",
                        fluids[fi].getFluid()
                            .getName());
                }
            }
        } catch (Throwable ignored) {}
    }

    private static boolean initQFT(Object mte) {
        try {
            Class<?> cls = mte.getClass();
            qftFocus = findFieldUp(cls, "mFocusingTier");
            qftCraft = findFieldUp(cls, "mCraftingTier");
            qftLogic = findFieldUp(cls, "processingLogic");
            if (qftLogic == null) return false;

            Object logic = qftLogic.get(mte);
            if (logic == null) return false;
            qftCircuit = logic.getClass()
                .getDeclaredMethod("findProgrammedCircuitNumber");
            qftCircuit.setAccessible(true);

            qftRecipe = findFieldUp(logic.getClass(), "lastRecipe");
            if (qftRecipe == null) return false;
            qftOut = findFieldUp(qftRecipe.getType(), "mOutputs");
            qftFluidOut = findFieldUp(qftRecipe.getType(), "mFluidOutputs");
            if (qftOut == null || qftFluidOut == null) return false;
            qftChances = findFieldUp(logic.getClass(), "chances");
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static final String[] MODULE_CLASSES = { "tectech.thing.metaTileEntity.multi.godforge.MTESmeltingModule",
        "tectech.thing.metaTileEntity.multi.godforge.MTEMoltenModule",
        "tectech.thing.metaTileEntity.multi.godforge.MTEPlasmaModule",
        "tectech.thing.metaTileEntity.multi.godforge.MTEExoticModule" };

    private static volatile boolean modInReady = false;
    private static Field modLogic;
    private static Field modFluids;

    private static void appendModuleInputs(Object mte, NBTTagCompound tag) {
        try {
            String cn = mte.getClass()
                .getName();
            boolean hit = false;
            for (String c : MODULE_CLASSES) {
                if (c.equals(cn)) {
                    hit = true;
                    break;
                }
            }
            if (!hit) return;
            if (!modInReady) modInReady = initModuleInputs(mte);
            if (!modInReady) return;

            Object logic = modLogic.get(mte);
            if (logic == null) return;
            Object raw = modFluids.get(logic);
            if (!(raw instanceof FluidStack[])) return;

            FluidStack[] fs = (FluidStack[]) raw;
            NBTTagCompound c = new NBTTagCompound();
            int n = 0;
            for (int i = 0; i < fs.length && n < 16; i++) {
                if (fs[i] == null || fs[i].getFluid() == null) continue;
                c.setString(
                    n + "n",
                    fs[i].getFluid()
                        .getName());
                c.setInteger(n + "a", fs[i].amount);
                n++;
            }
            c.setInteger("count", n);
            tag.setTag("ooModFluids", c);
        } catch (Throwable ignored) {}
    }

    private static boolean initModuleInputs(Object mte) {
        try {
            modLogic = findFieldUp(mte.getClass(), "processingLogic");
            if (modLogic == null) return false;
            Object logic = modLogic.get(mte);
            if (logic == null) return false;
            modFluids = findFieldUp(logic.getClass(), "inputFluids");
            return modFluids != null;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static final String FORGE_CLASS = "tectech.thing.metaTileEntity.multi.godforge.MTEForgeOfGods";

    private static volatile boolean fogReady = false;
    private static Method fogGetData;
    private static Field fogProgress;
    private static Field fogPctPow;
    private static Field fogPctRec;
    private static Field fogPctFuel;
    private static Field fogPctStr;

    private static void appendForgeInfo(Object mte, NBTTagCompound tag) {
        try {
            if (!FORGE_CLASS.equals(
                mte.getClass()
                    .getName()))
                return;
            if (!fogReady) fogReady = initForge(mte);
            if (!fogReady) return;

            Object data = fogGetData.invoke(mte);
            if (data == null) return;

            if (fogProgress != null) {
                Object raw = fogProgress.get(data);
                if (raw instanceof int[]) {
                    int[] mp = (int[]) raw;
                    for (int i = 0; i < mp.length && i < 4; i++) tag.setInteger("ooFogM" + i, mp[i]);
                }
            }
            if (fogPctPow != null) tag.setFloat("ooFogP0", fogPctPow.getFloat(data));
            if (fogPctRec != null) tag.setFloat("ooFogP1", fogPctRec.getFloat(data));
            if (fogPctFuel != null) tag.setFloat("ooFogP2", fogPctFuel.getFloat(data));
            if (fogPctStr != null) tag.setFloat("ooFogP3", fogPctStr.getFloat(data));
        } catch (Throwable ignored) {}
    }

    private static boolean initForge(Object mte) {
        try {
            fogGetData = mte.getClass()
                .getMethod("getData");
            Object data = fogGetData.invoke(mte);
            if (data == null) return false;
            Class<?> dc = data.getClass();
            fogProgress = findFieldUp(dc, "milestoneProgress");
            fogPctPow = findFieldUp(dc, "powerMilestonePercentage");
            fogPctRec = findFieldUp(dc, "recipeMilestonePercentage");
            fogPctFuel = findFieldUp(dc, "fuelMilestonePercentage");
            fogPctStr = findFieldUp(dc, "structureMilestonePercentage");
            return fogProgress != null && fogPctPow != null
                && fogPctRec != null
                && fogPctFuel != null
                && fogPctStr != null;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static final String BEAMLINE_PACKAGE = "gregtech.common.tileentities.machines.multi.beamcrafting.";

    private static volatile boolean beamReady = false;
    private static volatile boolean beamBroken = false;
    private static Field beamInHatches;
    private static Field beamOutHatches;
    private static Field beamPacket;
    private static Method beamGetContent;
    private static Method beamGetEnergy;
    private static Method beamGetRate;
    private static Method beamGetFocus;
    private static Method beamGetParticle;
    private static Method beamGetParticleName;
    private static Field beamParticleShort;
    private static Field beamAdvancedOut;
    private static Field beamAcceptedMap;

    private static boolean initBeamline() {
        try {
            ClassLoader loader = GTCompat.class.getClassLoader();
            Class<?> base = find(loader, "gregtech.common.tileentities.machines.multi.beamcrafting.MTEBeamMultiBase");
            Class<?> connector = find(loader, "gtnhlanth.common.hatch.MTEHatchBeamlineConnector");
            Class<?> packet = find(loader, "gtnhlanth.common.beamline.BeamLinePacket");
            Class<?> info = find(loader, "gtnhlanth.common.beamline.BeamInformation");
            Class<?> particle = find(loader, "gtnhlanth.common.beamline.Particle");
            Class<?> advanced = find(loader, BEAMLINE_PACKAGE + "MTEHatchAdvancedOutputBeamline");
            if (base == null || connector == null || packet == null || info == null || particle == null) return false;
            beamInHatches = findFieldUp(base, "mInputBeamline");
            beamOutHatches = findFieldUp(base, "mOutputBeamline");
            beamAdvancedOut = findFieldUp(base, "mAdvancedOutputBeamline");
            beamAcceptedMap = advanced != null ? findFieldUp(advanced, "acceptedInputMap") : null;
            beamPacket = findFieldUp(connector, "dataPacket");
            beamGetContent = findMethod(packet, "getContent");
            beamGetEnergy = findMethod(info, "getEnergy");
            beamGetRate = findMethod(info, "getRate");
            beamGetFocus = findMethod(info, "getFocus");
            beamGetParticle = findMethod(info, "getParticle");
            beamGetParticleName = findMethod(particle, "getName");
            beamParticleShort = findFieldUp(particle, "shortName");
            return beamInHatches != null && beamOutHatches != null
                && beamPacket != null
                && beamGetContent != null
                && beamGetEnergy != null
                && beamGetRate != null
                && beamGetFocus != null;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static void appendBeamlineInfo(Object mte, NBTTagCompound tag) {
        String className = mte.getClass()
            .getName();
        if (!className.startsWith(BEAMLINE_PACKAGE)) return;
        if (beamBroken) return;
        if (!beamReady) {
            beamReady = initBeamline();
            if (!beamReady) {
                beamBroken = true;
                return;
            }
        }
        try {
            readBeamline(tag, "ooBeamIn", (List<?>) beamInHatches.get(mte));
            readBeamline(tag, "ooBeamOut", (List<?>) beamOutHatches.get(mte));
            appendBeamSplitterInfo(tag, mte);
        } catch (Throwable ignored) {}
    }

    private static void readBeamline(NBTTagCompound tag, String prefix, List<?> hatches) {
        if (hatches == null) return;
        try {
            for (Object hatch : hatches) {
                if (hatch == null) continue;
                Object packet = beamPacket.get(hatch);
                if (packet == null) continue;
                Object info = beamGetContent.invoke(packet);
                if (info == null) continue;
                tag.setFloat(prefix + "Energy", ((Number) beamGetEnergy.invoke(info)).floatValue());
                tag.setInteger(prefix + "Rate", ((Number) beamGetRate.invoke(info)).intValue());
                tag.setFloat(prefix + "Focus", ((Number) beamGetFocus.invoke(info)).floatValue());
                if (beamGetParticle != null && beamGetParticleName != null) {
                    Object particle = beamGetParticle.invoke(info);
                    if (particle != null) {
                        Object name = beamGetParticleName.invoke(particle);
                        if (name instanceof String) tag.setString(prefix + "ParticleName", (String) name);
                        if (beamParticleShort != null) {
                            Object shortName = beamParticleShort.get(particle);
                            if (shortName instanceof String)
                                tag.setString(prefix + "ParticleShort", (String) shortName);
                        }
                    }
                }
                return;
            }
        } catch (Throwable ignored) {}
    }

    /* 分束器：数接受当前粒子的高级输出仓，按口均分后的通量 */
    private static void appendBeamSplitterInfo(NBTTagCompound tag, Object mte) {
        if (beamAdvancedOut == null || beamAcceptedMap == null) return;
        try {
            List<?> advancedOut = (List<?>) beamAdvancedOut.get(mte);
            if (advancedOut == null) return;
            tag.setInteger("ooSplitterOutCount", advancedOut.size());
            String currentParticle = null;
            int inputRate = 0;
            List<?> inHatches = (List<?>) beamInHatches.get(mte);
            if (inHatches != null) {
                for (Object hatch : inHatches) {
                    if (hatch == null) continue;
                    Object packet = beamPacket.get(hatch);
                    if (packet == null) continue;
                    Object info = beamGetContent.invoke(packet);
                    if (info == null) continue;
                    if (beamGetParticle != null && beamGetParticleName != null) {
                        Object particle = beamGetParticle.invoke(info);
                        if (particle != null) {
                            Object name = beamGetParticleName.invoke(particle);
                            if (name instanceof String) currentParticle = (String) name;
                        }
                    }
                    inputRate = ((Number) beamGetRate.invoke(info)).intValue();
                    break;
                }
            }
            int accepted = 0;
            if (currentParticle != null) {
                for (Object hatch : advancedOut) {
                    if (hatch == null) continue;
                    Object map = beamAcceptedMap.get(hatch);
                    if (!(map instanceof Map)) continue;
                    for (Map.Entry<?, ?> entry : ((Map<?, ?>) map).entrySet()) {
                        if (entry.getKey() == null) continue;
                        Object name = beamGetParticleName.invoke(entry.getKey());
                        if (currentParticle.equals(name) && Boolean.TRUE.equals(entry.getValue())) {
                            accepted++;
                            break;
                        }
                    }
                }
            }
            tag.setInteger("ooSplitterAcceptCount", accepted);
            tag.setInteger("ooSplitterOutRate", accepted > 0 ? inputRate / accepted : 0);
        } catch (Throwable ignored) {}
    }

    private static Field findFieldUp(Class<?> cls, String name) {
        for (Class<?> c = cls; c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f;
            } catch (Throwable ignored) {}
        }
        return null;
    }

    private static void appendAntimatterForge(Object mte, NBTTagCompound tag) {
        try {
            Class<?> cls = mte.getClass();
            if (!"goodgenerator.blocks.tileEntity.AntimatterForge".equals(cls.getName())) return;

            Field modifierField = cls.getDeclaredField("modifiers");
            modifierField.setAccessible(true);
            Object rawModifiers = modifierField.get(mte);
            if (rawModifiers instanceof float[]) {
                float[] mods = (float[]) rawModifiers;
                if (mods.length >= 4) {
                    tag.setFloat("ooForgeM", mods[0]);
                    tag.setFloat("ooForgeG", mods[1]);
                    tag.setFloat("ooForgeC", mods[2]);
                    tag.setFloat("ooForgeA", mods[3]);
                }
            }

            Field fluidField = cls.getDeclaredField("upgradeFluids");
            fluidField.setAccessible(true);
            Object rawFluids = fluidField.get(mte);
            if (rawFluids instanceof FluidStack[]) {
                FluidStack[] fluids = (FluidStack[]) rawFluids;
                for (int i = 0; i < fluids.length && i < 4; i++) {
                    if (fluids[i] == null) continue;
                    String name = fluids[i].getLocalizedName();
                    if (name != null) tag.setString("ooForgeF" + i, name);
                }
            }
        } catch (Throwable ignored) {}
    }

    private static void appendBECDiodeInfo(Object mte, NBTTagCompound tag) {
        try {
            if (!"tectech.thing.metaTileEntity.multi.bec.MTEBECDiode".equals(
                mte.getClass()
                    .getName()))
                return;

            Field networkField = findFieldUp(mte.getClass(), "network");
            if (networkField == null) return;
            Object network = networkField.get(mte);
            if (network == null) return;

            Class<?> notableElement = Class.forName(
                "tectech.mechanics.boseEinsteinCondensate.NotableBECFactoryElement",
                false,
                mte.getClass()
                    .getClassLoader());
            Method getStored = findMethod(network.getClass(), "getStoredCondensate", notableElement);
            if (getStored == null) return;
            Object stored = getStored.invoke(network, mte);
            if (!(stored instanceof Map)) return;

            NBTTagCompound netTag = new NBTTagCompound();
            for (Map.Entry<?, ?> e : ((Map<?, ?>) stored).entrySet()) {
                if (!(e.getKey() instanceof Fluid)) continue;
                netTag.setLong(((Fluid) e.getKey()).getName(), ((Number) e.getValue()).longValue());
            }
            tag.setTag("ooBECNetCondensate", netTag);
        } catch (Throwable ignored) {}
    }

    private static void appendBECAssemblerInfo(Object mte, NBTTagCompound tag) {
        try {
            if (!"tectech.thing.metaTileEntity.multi.bec.MTEBECAssembler".equals(
                mte.getClass()
                    .getName()))
                return;

            Method getNanites = findMethod(mte.getClass(), "getAvailableNanites");
            Method getTier = findMethod(mte.getClass(), "getCurrentNaniteTier");
            if (getNanites == null || getTier == null) return;

            tag.setInteger("ooBECNaniteCount", ((Number) getNanites.invoke(mte)).intValue());

            Object tier = getTier.invoke(mte);
            if (tier != null) {
                Method describe = findMethod(tier.getClass(), "describe");
                tag.setString(
                    "ooBECNaniteTierName",
                    describe != null ? (String) describe.invoke(tier) : tier.toString());
            }

            Field networkField = findFieldUp(mte.getClass(), "network");
            if (networkField == null) return;
            Object network = networkField.get(mte);
            if (network == null) return;

            Class<?> notableElement = Class.forName(
                "tectech.mechanics.boseEinsteinCondensate.NotableBECFactoryElement",
                false,
                mte.getClass()
                    .getClassLoader());
            Method getStored = findMethod(network.getClass(), "getStoredCondensate", notableElement);
            if (getStored == null) return;
            Object stored = getStored.invoke(network, mte);
            if (!(stored instanceof Map)) return;

            NBTTagCompound netTag = new NBTTagCompound();
            for (Map.Entry<?, ?> e : ((Map<?, ?>) stored).entrySet()) {
                if (!(e.getKey() instanceof Fluid)) continue;
                netTag.setLong(((Fluid) e.getKey()).getName(), ((Number) e.getValue()).longValue());
            }
            tag.setTag("ooBECNetCondensate", netTag);
        } catch (Throwable ignored) {}
    }

    private static void appendBECIONodeInfo(Object mte, NBTTagCompound tag) {
        try {
            if (!"tectech.thing.metaTileEntity.multi.bec.MTEBECIONode".equals(
                mte.getClass()
                    .getName()))
                return;

            Method getState = findMethod(mte.getClass(), "getStateEnum");
            if (getState != null) tag.setString("ooBECIONodeState", ((Enum<?>) getState.invoke(mte)).name());

            Method maxParallel = findDeclaredMethod(mte.getClass(), "getControllerMaxParallel");
            if (maxParallel != null) tag.setInteger("ooBECIONodeMaxParallel", (Integer) maxParallel.invoke(mte));

            Method available = findMethod(mte.getClass(), "getAvailableNanites");
            if (available != null) tag.setInteger("ooBECIONodeNaniteCount", (Integer) available.invoke(mte));

            Method getAssembler = findDeclaredMethod(mte.getClass(), "getAssembler");
            if (getAssembler != null) {
                Object assembler = getAssembler.invoke(mte);
                if (assembler != null) {
                    Method currentTier = findMethod(assembler.getClass(), "getCurrentNaniteTier");
                    if (currentTier != null) {
                        Object tier = currentTier.invoke(assembler);
                        if (tier != null) {
                            Method describe = findMethod(tier.getClass(), "describe");
                            tag.setString(
                                "ooBECIONodeProvidedTierName",
                                describe != null ? (String) describe.invoke(tier) : tier.toString());
                        }
                    }
                }
            }

            Field tierField = findFieldUp(mte.getClass(), "requiredTier");
            if (tierField != null) {
                Object tier = tierField.get(mte);
                if (tier != null) {
                    Method describe = findMethod(tier.getClass(), "describe");
                    tag.setString(
                        "ooBECIONodeTierName",
                        describe != null ? (String) describe.invoke(tier) : tier.toString());
                }
            }

            Method nextSwitch = findDeclaredMethod(mte.getClass(), "getNextNaniteSwitch");
            if (nextSwitch != null) {
                Object step = nextSwitch.invoke(mte);
                if (step != null) {
                    Method nanite = findMethod(step.getClass(), "nanite");
                    if (nanite != null) {
                        Object tier = nanite.invoke(step);
                        if (tier != null) {
                            Method describe = findMethod(tier.getClass(), "describe");
                            tag.setString(
                                "ooBECIONodeNextTierName",
                                describe != null ? (String) describe.invoke(tier) : tier.toString());
                        }
                    }
                }
            }
        } catch (Throwable ignored) {}
    }

    private static Class<?> find(ClassLoader loader, String name) {
        try {
            return Class.forName(name, false, loader);
        } catch (Throwable e) {
            return null;
        }
    }

    private static Method findMethod(Class<?> owner, String name, Class<?>... params) {
        try {
            return owner.getMethod(name, params);
        } catch (Throwable e) {
            return null;
        }
    }

    private static Method findDeclaredMethod(Class<?> owner, String name, Class<?>... params) {
        for (Class<?> c = owner; c != null; c = c.getSuperclass()) {
            try {
                Method m = c.getDeclaredMethod(name, params);
                m.setAccessible(true);
                return m;
            } catch (Throwable ignored) {}
        }
        return null;
    }
}
