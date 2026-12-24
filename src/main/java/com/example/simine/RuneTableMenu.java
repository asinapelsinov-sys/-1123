package com.example.simine;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Интерфейс рунного стола.
 * Режим 1: [предмет] + [руна] -> анимация -> [результат].
 * Режим 2 (починка): [предмет с руной починки] без руны -> оплата уровнями опыта -> [починенный предмет].
 */
public class RuneTableMenu extends AbstractContainerMenu {

    /** Длительность анимации в тиках. */
    public static final int DURATION = 50;

    public static final int STATUS_EMPTY = 0;
    public static final int STATUS_READY = 1;
    public static final int STATUS_INCOMPATIBLE = 2;
    public static final int STATUS_ALREADY = 3;
    public static final int STATUS_TAKE = 4;
    public static final int STATUS_REPAIR_READY = 5;
    public static final int STATUS_REPAIR_NO_XP = 6;
    public static final int STATUS_NOT_DAMAGED = 7;
    public static final int STATUS_CONFLICT = 8;
    /** На предмете уже максимум рун (4). */
    public static final int STATUS_MAX = 9;
    /** Две руны (или руна и свиток) можно скрестить в рунный свиток. */
    public static final int STATUS_COMBINE_READY = 10;
    public static final int STATUS_CANT_COMBINE = 11;

    private final Container container = new SimpleContainer(3) {
        @Override
        public void setChanged() {
            super.setChanged();
            RuneTableMenu.this.slotsChanged(this);
        }
    };

    private final ContainerLevelAccess access;
    private final Player player;

    private final DataSlot progress = DataSlot.standalone();
    private final DataSlot status = DataSlot.standalone();
    private final DataSlot cost = DataSlot.standalone();
    private long startTime;

    /** Клиентский конструктор. */
    public RuneTableMenu(int id, Inventory inventory) {
        this(id, inventory, ContainerLevelAccess.NULL);
    }

    public RuneTableMenu(int id, Inventory inventory, ContainerLevelAccess access) {
        super(ModMenus.RUNE_TABLE, id);
        this.access = access;
        this.player = inventory.player;

        // 0 - предмет, 1 - руна, 2 - результат
        this.addSlot(new Slot(container, 0, 37, 27) {
            @Override public boolean mayPlace(ItemStack stack) { return progress.get() == 0; }
            @Override public boolean mayPickup(Player p) { return progress.get() == 0; }
        });
        this.addSlot(new Slot(container, 1, 77, 27) {
            @Override public boolean mayPlace(ItemStack stack) {
                return progress.get() == 0 && stack.getItem() instanceof RuneItem;
            }
            @Override public boolean mayPickup(Player p) { return progress.get() == 0; }
        });
        this.addSlot(new Slot(container, 2, 131, 27) {
            @Override public boolean mayPlace(ItemStack stack) { return false; }
        });

        // инвентарь игрока (слоты 3..29) и хотбар (30..38)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(inventory, col, 8 + col * 18, 142));
        }

        this.addDataSlot(progress);
        this.addDataSlot(status);
        this.addDataSlot(cost);
    }

    public int getProgress() { return progress.get(); }
    public int getStatus() { return status.get(); }
    /** Цена починки в уровнях (для режима починки). */
    public int getCost() { return cost.get(); }

    private boolean hasLevels(int levels) {
        return player.getAbilities().instabuild || player.experienceLevel >= levels;
    }

    private int computeStatus() {
        ItemStack item = container.getItem(0);
        ItemStack rune = container.getItem(1);
        cost.set(0);
        if (!container.getItem(2).isEmpty()) return STATUS_TAKE;
        if (item.isEmpty()) return STATUS_EMPTY;

        if (rune.isEmpty()) {
            // режим починки: предмет с руной починки, руны в слоте нет
            if (item.has(ModComponents.REPAIR_RUNE)) {
                if (!item.isDamaged()) return STATUS_NOT_DAMAGED;
                int c = RepairRuneItem.repairCost(item);
                cost.set(c);
                return hasLevels(c) ? STATUS_REPAIR_READY : STATUS_REPAIR_NO_XP;
            }
            return STATUS_EMPTY;
        }

        if (!(rune.getItem() instanceof RuneItem runeItem)) return STATUS_INCOMPATIBLE;
        // скрещивание: в слоте предмета лежит руна (или свиток) - получится рунный свиток, максимум 4 руны
        if (item.getItem() instanceof RuneItem) {
            return RuneScrollItem.canCombine(item, rune) ? STATUS_COMBINE_READY : STATUS_CANT_COMBINE;
        }
        // Мощный арбалет нельзя комбинировать ни с какой другой руной
        if (item.getItem() instanceof PowerCrossbowItem && !(runeItem instanceof PowerShotRuneItem)) {
            return STATUS_CONFLICT;
        }
        if (ModComponents.runeCount(item) + runeItem.runeWeight(rune) > ModComponents.MAX_RUNES) return STATUS_MAX;
        return switch (runeItem.checkWith(item, rune, player.level())) {
            case OK -> STATUS_READY;
            case INCOMPATIBLE -> STATUS_INCOMPATIBLE;
            case ALREADY -> STATUS_ALREADY;
            case CONFLICT -> STATUS_CONFLICT;
        };
    }

    @Override
    public void slotsChanged(Container changed) {
        if (changed == container && !player.level().isClientSide && progress.get() == 0) {
            status.set(computeStatus());
        }
        super.slotsChanged(changed);
    }

    /** Кнопка "Улучшить / Починить" (id 0). Выполняется на сервере. */
    @Override
    public boolean clickMenuButton(Player p, int id) {
        if (id != 0 || progress.get() != 0) return false;
        int s = computeStatus();
        status.set(s);
        if (s == STATUS_READY || s == STATUS_REPAIR_READY || s == STATUS_COMBINE_READY) {
            startTime = p.level().getGameTime();
            progress.set(1);
            work(true);
            p.level().playSound(null, p.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE,
                    SoundSource.PLAYERS, 1.0F, 1.0F);
            return true;
        }
        return false;
    }

    /** Вызывается каждый тик сервера для открытого меню. */
    public void serverTick() {
        if (player.level().isClientSide) return;

        if (progress.get() == 0) {
            // обновляем статус: у игрока мог измениться опыт
            int s = computeStatus();
            if (s != status.get()) status.set(s);
            return;
        }
        long elapsed = player.level().getGameTime() - startTime;
        if (elapsed >= DURATION) {
            finish();
        } else {
            progress.set((int) elapsed + 1);
        }
    }

    private void finish() {
        ItemStack item = container.getItem(0);
        ItemStack rune = container.getItem(1);
        int s = computeStatus();
        ItemStack result;

        if (s == STATUS_COMBINE_READY) {
            // скрещивание рун: две руны превращаются в один рунный свиток
            result = RuneScrollItem.combine(item, rune);
            item.shrink(1);
            rune.shrink(1);
            damageHammer();
        } else if (s == STATUS_READY && rune.getItem() instanceof RuneItem runeItem) {
            // одна руна превращает consumeCount предметов (обычно 1, сахар - вся стопка)
            int count = Math.max(1, Math.min(item.getCount(), runeItem.consumeCount(item)));
            int before = ModComponents.runeCount(item);
            result = runeItem.applyWith(item.copyWithCount(count), rune, player.level());
            result.set(ModComponents.RUNE_COUNT, before + runeItem.runeWeight(rune));   // максимум 4 руны на предмете
            item.shrink(count);
            rune.shrink(1);
            damageHammer(); // наложение руны стоит 1 прочности молота
            grantFirstRuneAdvancement();
        } else if (s == STATUS_REPAIR_READY) {
            int levels = cost.get();
            result = item.copyWithCount(1);
            result.setDamageValue(0);
            if (!player.getAbilities().instabuild) {
                player.giveExperienceLevels(-levels);
            }
            item.shrink(1);
        } else {
            progress.set(0);
            work(false);
            status.set(s);
            return;
        }

        if (item.isEmpty()) container.setItem(0, ItemStack.EMPTY);
        if (rune.isEmpty()) container.setItem(1, ItemStack.EMPTY);
        container.setItem(2, result);
        progress.set(0);
        work(false);

        player.level().playSound(null, player.blockPosition(), SoundEvents.ANVIL_USE,
                SoundSource.PLAYERS, 1.0F, 1.2F);
        if (player.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                    player.getX(), player.getY() + 1.0, player.getZ(), 18, 0.5, 0.6, 0.5, 0.05);
        }
        container.setChanged();
        status.set(computeStatus());
    }

    /** Скрытое испытание «Альтернатива чарам» - за первое наложение руны. */
    private void grantFirstRuneAdvancement() {
        if (player instanceof ServerPlayer serverPlayer && serverPlayer.getServer() != null) {
            AdvancementHolder holder = serverPlayer.getServer().getAdvancements()
                    .get(ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "first_rune"));
            if (holder != null) {
                serverPlayer.getAdvancements().award(holder, "applied");
            }
        }
    }

    /** Молот в руке теряет 1 прочность при наложении руны. */
    private void damageHammer() {
        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();
        if (main.is(ModItems.HAMMER)) {
            main.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        } else if (off.is(ModItems.HAMMER)) {
            off.hurtAndBreak(1, player, EquipmentSlot.OFFHAND);
        }
    }

    @Override
    public ItemStack quickMoveStack(Player p, int index) {
        if (progress.get() > 0) return ItemStack.EMPTY;
        ItemStack copy = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack stack = slot.getItem();
            copy = stack.copy();
            if (index < 3) {
                if (!this.moveItemStackTo(stack, 3, 39, true)) return ItemStack.EMPTY;
            } else if (stack.getItem() instanceof RuneItem) {
                // руна идёт в слот руны, а если он занят - в слот предмета (для скрещивания двух рун)
                if (!this.moveItemStackTo(stack, 1, 2, false) && !this.moveItemStackTo(stack, 0, 1, false)) return ItemStack.EMPTY;
            } else {
                if (!this.moveItemStackTo(stack, 0, 1, false)) return ItemStack.EMPTY;
            }
            if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
            if (stack.getCount() == copy.getCount()) return ItemStack.EMPTY;
            slot.onTake(p, stack);
        }
        return copy;
    }

    @Override
    public boolean stillValid(Player p) {
        // стол должен быть рядом, и молот - в руке
        return RuneTableBlock.holdsHammer(p)
                && access.evaluate((level, pos) -> level.getBlockState(pos).is(ModItems.RUNE_TABLE)
                && p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0, true);
    }

    /** Зубы и глаз стола работают, пока идёт наложение. */
    private void work(boolean on) {
        access.execute((level, pos) -> {
            if (level.getBlockEntity(pos) instanceof RuneTableBlockEntity be) be.setWork(level, on);
        });
    }

    @Override
    public void removed(Player p) {
        super.removed(p);
        work(false);
        this.clearContainer(p, container); // вещи возвращаются игроку
    }
}
