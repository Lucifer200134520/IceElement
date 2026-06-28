package com.myaddons.icecasts;

import com.projectkorra.projectkorra.BendingPlayer;
import com.projectkorra.projectkorra.Element;
import com.projectkorra.projectkorra.GeneralMethods;
import com.projectkorra.projectkorra.ProjectKorra;
import com.projectkorra.projectkorra.ability.AddonAbility;
import com.projectkorra.projectkorra.ability.IceAbility;
import com.projectkorra.projectkorra.configuration.ConfigManager;
import com.projectkorra.projectkorra.util.DamageHandler;
import com.projectkorra.projectkorra.util.TempBlock;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;

public class IceMirrors extends IceAbility implements AddonAbility {

    private static Listener listener;

    private long placeCooldown, tpCooldown, duration;
    private double placeRange, tpRange, damage, shatterRadius;
    private int maxMirrors;

    private Location centerLoc;
    private List<TempBlock> mirrorBlocks;
    private long startTime;

    public IceMirrors() { super(null); }

    public IceMirrors(Player player) {
        super(player);
        if (bPlayer == null || !bPlayer.canBend(this) || bPlayer.isOnCooldown(this)) return;

        // НОВОЕ: Проверка на наличие источника воды или льда
        if (!hasSource(player)) {
            return;
        }

        setFields();

        List<IceMirrors> activeMirrors = new ArrayList<>(getAbilities(player, IceMirrors.class));
        if (activeMirrors.size() >= maxMirrors) {
            activeMirrors.get(0).remove(); // Удаляем самое старое зеркало
        }

        Block targetBlock = player.getTargetBlock(null, (int) placeRange);
        if (targetBlock == null || targetBlock.getType() == Material.AIR) return;

        this.centerLoc = targetBlock.getLocation().add(0, 1, 0);

        // НОВОЕ: Проверка на приват (нельзя ставить зеркала на чужой территории)
        if (GeneralMethods.isRegionProtectedFromBuild(this, centerLoc)) {
            return;
        }

        this.mirrorBlocks = new ArrayList<>();
        this.startTime = System.currentTimeMillis();

        buildMirror();

        if (!mirrorBlocks.isEmpty()) {
            start();
            bPlayer.addCooldown(this, placeCooldown);
            if (centerLoc.getWorld() != null) {
                centerLoc.getWorld().playSound(centerLoc, Sound.BLOCK_GLASS_PLACE, 1.0F, 1.2F);
            }
        }
    }

    // НОВОЕ: Метод проверки источника воды/льда
    private boolean hasSource(Player player) {
        // 1. Проверяем инвентарь игрока
        for (ItemStack item : player.getInventory().getContents()) {
            if (item == null) continue;
            Material mat = item.getType();

            if (mat == Material.WATER_BUCKET || mat == Material.ICE || mat == Material.PACKED_ICE || mat == Material.BLUE_ICE) {
                return true;
            }

            if (mat == Material.POTION) {
                ItemMeta meta = item.getItemMeta();
                if (meta instanceof PotionMeta) {
                    PotionMeta pMeta = (PotionMeta) meta;
                    if (pMeta.getBasePotionData().getType() == PotionType.WATER) {
                        return true;
                    }
                }
            }
        }

        // 2. Проверяем блоки вокруг игрока в радиусе 5 блоков
        Location loc = player.getLocation();
        int radius = 5;
        for (int x = -radius; x <= radius; x++) {
            for (int y = -radius; y <= radius; y++) {
                for (int z = -radius; z <= radius; z++) {
                    if (x * x + y * y + z * z <= radius * radius) {
                        Block block = loc.clone().add(x, y, z).getBlock();
                        Material mat = block.getType();
                        if (mat == Material.WATER || mat == Material.ICE || mat == Material.PACKED_ICE || mat == Material.BLUE_ICE || mat == Material.SNOW_BLOCK || mat == Material.SNOW) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    private void setFields() {
        FileConfiguration config = ConfigManager.defaultConfig.get();
        String path = "ExtraAbilities.Lucifer200134520.IceMirrors.";
        this.placeCooldown = config.getLong(path + "PlaceCooldown", 2000);
        this.tpCooldown = config.getLong(path + "TeleportCooldown", 6000);
        this.duration = config.getLong(path + "Duration", 15000);
        this.placeRange = config.getDouble(path + "PlaceRange", 15.0);
        this.tpRange = config.getDouble(path + "TeleportRange", 40.0);
        this.damage = config.getDouble(path + "ShatterDamage", 7.0);
        this.shatterRadius = config.getDouble(path + "ShatterRadius", 4.0);
        this.maxMirrors = config.getInt(path + "MaxMirrors", 5);
    }

    private void buildMirror() {
        Vector dir = player.getLocation().getDirection().setY(0).normalize();
        Vector right = dir.clone().crossProduct(new Vector(0, 1, 0)).normalize();

        for (int w = -1; w <= 1; w++) {
            for (int h = 0; h <= 2; h++) {
                Location loc = centerLoc.clone().add(right.clone().multiply(w)).add(0, h, 0);
                Block b = loc.getBlock();

                // НОВОЕ: Дополнительная проверка на приват для каждого блока зеркала
                if (GeneralMethods.isTransparent(b) && !GeneralMethods.isRegionProtectedFromBuild(this, loc)) {
                    TempBlock tb = new TempBlock(b, Material.ICE);
                    mirrorBlocks.add(tb);
                }
            }
        }
    }

    @Override
    public void progress() {
        if (player == null || System.currentTimeMillis() > startTime + duration) {
            remove();
            return;
        }

        if (Math.random() > 0.6 && centerLoc.getWorld() != null) {
            Location pLoc = centerLoc.clone().add(0, 1, 0);
            centerLoc.getWorld().spawnParticle(Particle.FIREWORKS_SPARK, pLoc, 2, 1.0, 1.0, 1.0, 0.01);
        }
    }

    public static void tryTeleport(Player player) {
        BendingPlayer bPlayer = BendingPlayer.getBendingPlayer(player);
        if (bPlayer == null || bPlayer.isOnCooldown("IceMirrorsTeleport")) return;

        List<IceMirrors> mirrors = new ArrayList<>(getAbilities(player, IceMirrors.class));
        if (mirrors.isEmpty()) return;

        IceMirrors targetMirror = null;
        double minAngle = 45.0;

        for (IceMirrors mirror : mirrors) {

            Vector toMirror = mirror.centerLoc.clone().add(0, 1, 0).toVector().subtract(player.getEyeLocation().toVector());
            if (toMirror.length() > mirror.tpRange) continue;

            double angle = Math.toDegrees(player.getEyeLocation().getDirection().angle(toMirror));
            if (angle < minAngle) {
                minAngle = angle;
                targetMirror = mirror;
            }
        }

        if (targetMirror != null) {
            targetMirror.shatterAndTeleport();
            bPlayer.addCooldown("IceMirrorsTeleport", targetMirror.tpCooldown);
        }
    }

    private void shatterAndTeleport() {
        if (centerLoc.getWorld() == null) return;

        player.getWorld().spawnParticle(Particle.SNOW_SHOVEL, player.getLocation().add(0, 1, 0), 30, 0.5, 0.5, 0.5, 0.1);
        revertBlocks();

        Location tpLoc = centerLoc.clone();
        tpLoc.setDirection(player.getLocation().getDirection());
        player.teleport(tpLoc);

        centerLoc.getWorld().playSound(centerLoc, Sound.BLOCK_GLASS_BREAK, 2.0F, 0.5F);
        centerLoc.getWorld().playSound(centerLoc, Sound.ENTITY_ITEM_BREAK, 1.5F, 1.0F);
        centerLoc.getWorld().spawnParticle(Particle.BLOCK_CRACK, centerLoc.clone().add(0,1,0), 100, 1.0, 1.0, 1.0, 0.2, Bukkit.createBlockData(Material.ICE));

        for (Entity entity : GeneralMethods.getEntitiesAroundPoint(centerLoc, shatterRadius)) {
            // НОВОЕ: Игнорируем стойки для брони (ArmorStand)
            if (entity instanceof LivingEntity && entity.getEntityId() != player.getEntityId() && !(entity instanceof ArmorStand)) {
                LivingEntity le = (LivingEntity) entity;

                // НОВОЕ: Разделение урона (мобы / игроки)
                if (le instanceof Player) {
                    DamageHandler.damageEntity(le, damage, this);
                } else {
                    le.damage(damage, player);
                }

                le.addPotionEffect(new PotionEffect(PotionEffectType.SLOW, 60, 2));
            }
        }
        remove();
    }

    private void revertBlocks() {
        if (mirrorBlocks != null) {
            for (TempBlock tb : mirrorBlocks) tb.revertBlock();
            mirrorBlocks.clear();
        }
    }

    @Override
    public void remove() {
        super.remove();
        revertBlocks();
    }

    @Override public long getCooldown() { return placeCooldown; }
    @Override public Location getLocation() { return centerLoc; }
    @Override public String getName() { return "IceMirrors"; }
    @Override public boolean isHarmlessAbility() { return false; }
    @Override public boolean isSneakAbility() { return true; }
    @Override public String getAuthor() { return "Lucifer200134520"; }
    @Override public String getVersion() { return "1.0"; }
    @Override public Element getElement() { return Element.ICE; }

    @Override
    public String getDescription() {
        return "Ледяные Зеркала. Нажмите Shift, чтобы установить зеркало. Наведитесь на установленное зеркало и нажмите ЛКМ, чтобы телепортироваться к нему. Цельтесь в центр зеркала:) (Требуется источник воды или льда)";
    }

    @Override
    public void load() {
        FileConfiguration config = ConfigManager.defaultConfig.get();
        String path = "ExtraAbilities.Lucifer200134520.IceMirrors.";
        config.addDefault(path + "PlaceCooldown", 2000);
        config.addDefault(path + "TeleportCooldown", 6000);
        config.addDefault(path + "Duration", 15000);
        config.addDefault(path + "PlaceRange", 15.0);
        config.addDefault(path + "TeleportRange", 40.0);
        config.addDefault(path + "ShatterDamage", 7.0);
        config.addDefault(path + "ShatterRadius", 4.0);
        config.addDefault(path + "MaxMirrors", 5);
        ConfigManager.defaultConfig.save();

        listener = new Listener() {
            @EventHandler
            public void onSneak(PlayerToggleSneakEvent event) {
                if (!event.isSneaking()) return;
                Player p = event.getPlayer();
                BendingPlayer bP = BendingPlayer.getBendingPlayer(p);
                if (bP != null && bP.canBend(bP.getBoundAbility()) && bP.getBoundAbilityName().equalsIgnoreCase("IceMirrors")) {
                    new IceMirrors(p);
                }
            }

            @EventHandler
            public void onClick(PlayerInteractEvent event) {
                if (event.getAction() != Action.LEFT_CLICK_AIR && event.getAction() != Action.LEFT_CLICK_BLOCK) return;
                Player p = event.getPlayer();
                BendingPlayer bP = BendingPlayer.getBendingPlayer(p);
                if (bP != null && bP.getBoundAbilityName().equalsIgnoreCase("IceMirrors")) {
                    IceMirrors.tryTeleport(p);
                }
            }
        };
        Bukkit.getPluginManager().registerEvents(listener, ProjectKorra.plugin);
    }

    @Override
    public void stop() {
        if (listener != null) PlayerInteractEvent.getHandlerList().unregister(listener);
        super.remove();
    }
}