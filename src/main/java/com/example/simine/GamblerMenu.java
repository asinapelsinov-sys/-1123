package com.example.simine;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * "Колесо удачи" (руна лудомана): кладём предметы слева, выбираем множитель, крутим колесо.
 * Шанс = 60% / множитель (x2 = 30% - максимум). Выигрыш: предметов становится в N раз больше
 * (справа). Проигрыш: предметы пропадают.
 */
public class GamblerMenu extends AbstractContainerMenu {

    /** Доступные множители. */
    public static final int[] MULTS = {2, 3, 4, 5, 8, 10};
    /** Шанс в десятых долях процента = 600 / множитель (x2 -> 30.0%). */
    public static int chanceTenths(int mult) {
        return 600 / mult;
    }

    /** Длительность вращения в тиках (4.5 секунды). */
    public static final int DURATION = 90;
    /** id кнопок: 0..5 - выбор множителя, 10 - запуск. */
    public static final int BUTTON_SPIN = 10;

    public static final int STATUS_EMPTY = 0;
    public static final int STATUS_READY = 1;
    public static final int STATUS_TAKE = 3;

    private final Container container = new SimpleContainer(2) {
        @Override
        public void setChanged() {
            super.setChanged();
            GamblerMenu.this.slotsChanged(this);
        }
    };

    private final Player player;
    private final DataSlot progress = DataSlot.standalone();
    private final DataSlot status = DataSlot.standalone();
    private final DataSlot multIndex = DataSlot.standalone();
    private final DataSlot startAngle = DataSlot.standalone();
    private final DataSlot target = DataSlot.standalone();

    // только сервер
    private long startTime;
    private boolean pendingWin;

    public GamblerMenu(int id, Inventory inventory) {
        super(ModMenus.GAMBLER, id);
        this.player = inventory.player;

        // 0 - вход (слева), 1 - результат (справа)
        this.addSlot(new Slot(container, 0, 18, 52) {
            @Override public boolean mayPlace(ItemStack stack) {
                return progress.get() == 0 && stack.getMaxStackSize() > 1; // только стакающиеся
            }
            @Override public boolean mayPickup(Player p) { return progress.get() == 0; }
        });
        this.addSlot(new Slot(container, 1, 142, 52) {
            @Override public boolean mayPlace(ItemStack stack) { return false; }
        });

        // инвентарь игрока (слоты 2..28) и хотбар (29..37)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, 168 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(inventory, col, 8 + col * 18, 226));
        }

        this.addDataSlot(progress);
        this.addDataSlot(status);
        this.addDataSlot(multIndex);
        this.addDataSlot(startAngle);
        this.addDataSlot(target);
    }

    public int getProgress() { return progress.get(); }
    public int getStatus() { return status.get(); }
    public int getMultIndex() { return multIndex.get(); }
    public int getStartAngle() { return startAngle.get(); }
    public int getTarget() { return target.get(); }

    /** Угол стрелки (градусы по часовой от верха) через t тиков после старта. Одинаков на клиенте и сервере. */
    public static float angleAt(float t, int start, int end) {
        float u = Mth.clamp(t / DURATION, 0.0F, 1.0F);
        float eased = 1.0F - (1.0F - u) * (1.0F - u) * (1.0F - u);
        int delta = Math.floorMod(end - start, 360);
        return start + eased * (360.0F * 5 + delta);
    }

    private int computeStatus() {
        if (!container.getItem(1).isEmpty()) return STATUS_TAKE;
        if (container.getItem(0).isEmpty()) return STATUS_EMPTY;
        return STATUS_READY;
    }

    @Override
    public void slotsChanged(Container changed) {
        if (changed == container && !player.level().isClientSide && progress.get() == 0) {
            status.set(computeStatus());
        }
        super.slotsChanged(changed);
    }

    @Override
    public boolean clickMenuButton(Player p, int id) {
        if (progress.get() != 0) return false;
        if (id >= 0 && id < MULTS.length) {
            multIndex.set(id);
            return true;
        }
        if (id == BUTTON_SPIN && computeStatus() == STATUS_READY) {
            startSpin(p);
            return true;
        }
        return false;
    }

    private void startSpin(Player p) {
        int mult = MULTS[multIndex.get()];
        int chance = chanceTenths(mult);
        // исход решается сразу и честно, анимация лишь показывает его
        pendingWin = p.level().random.nextInt(1000) < chance;
        float half = chance / 1000.0F * 360.0F / 2.0F; // половина дуги выигрыша

        int end;
        if (pendingWin) {
            float d = (p.level().random.nextFloat() * 2.0F - 1.0F) * Math.max(0.0F, half - 2.0F);
            end = Math.floorMod(Math.round(d), 360);
        } else {
            float zone = 360.0F - 2.0F * half - 4.0F;
            end = Math.round(half + 2.0F + p.level().random.nextFloat() * zone) % 360;
        }

        startAngle.set(target.get());
        target.set(end);
        startTime = p.level().getGameTime();
        progress.set(1);
        p.level().playSound(null, p.blockPosition(), Sfx.of("block.note_block.chime"),
                SoundSource.PLAYERS, 0.8F, 1.2F);
    }

    /** Каждый тик сервера для открытого меню. */
    public void serverTick() {
        if (player.level().isClientSide) return;
        if (progress.get() == 0) return;

        long elapsed = player.level().getGameTime() - startTime;
        if (elapsed >= DURATION) {
            finish();
            return;
        }
        float prev = angleAt(elapsed, startAngle.get(), target.get());
        float now = angleAt(elapsed + 1, startAngle.get(), target.get());
        if ((int) (prev / 24.0F) != (int) (now / 24.0F)) { // щелчки колеса
            player.level().playSound(null, player.blockPosition(), Sfx.of("block.note_block.hat"),
                    SoundSource.PLAYERS, 0.5F, 1.0F + 0.4F * (float) (elapsed) / DURATION);
        }
        progress.set((int) elapsed + 1);
    }

    private void finish() {
        ItemStack input = container.getItem(0);
        if (input.isEmpty()) {
            progress.set(0);
            status.set(computeStatus());
            return;
        }
        int count = input.getCount();
        ItemStack proto = input.copyWithCount(1);
        int mult = MULTS[multIndex.get()];
        container.setItem(0, ItemStack.EMPTY);

        if (pendingWin) {
            Achievements.grant(player, "full_house");
            int total = count * mult;
            int max = proto.getMaxStackSize();
            int first = Math.min(total, max);
            container.setItem(1, proto.copyWithCount(first));        // результат справа
            int rest = total - first;
            while (rest > 0) {                                        // остаток - сразу в инвентарь
                int n = Math.min(rest, max);
                player.getInventory().placeItemBackInInventory(proto.copyWithCount(n));
                rest -= n;
            }
            player.level().playSound(null, player.blockPosition(), Sfx.of("entity.player.levelup"),
                    SoundSource.PLAYERS, 1.0F, 1.0F);
            if (player.level() instanceof ServerLevel level) {
                level.sendParticles(ParticleTypes.SNOWFLAKE, player.getX(), player.getY() + 1.2, player.getZ(),
                        30, 0.6, 0.6, 0.6, 0.05);
            }
            player.displayClientMessage(Component.translatable("message.simine.gambler.win", mult), true);
        } else {
            player.level().playSound(null, player.blockPosition(), Sfx.of("entity.villager.no"),
                    SoundSource.PLAYERS, 1.0F, 0.9F);
            if (player.level() instanceof ServerLevel level) {
                level.sendParticles(ParticleTypes.SNOWFLAKE, player.getX(), player.getY() + 1.2, player.getZ(),
                        12, 0.4, 0.4, 0.4, 0.01);
            }
            player.displayClientMessage(Component.translatable("message.simine.gambler.lose"), true);
            if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
                DemonScene.onLoss(sp);
            }
        }
        progress.set(0);
        container.setChanged();
        status.set(computeStatus());
    }

    @Override
    public ItemStack quickMoveStack(Player p, int index) {
        if (progress.get() > 0) return ItemStack.EMPTY;
        ItemStack copy = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack stack = slot.getItem();
            copy = stack.copy();
            if (index < 2) {
                if (!this.moveItemStackTo(stack, 2, 38, true)) return ItemStack.EMPTY;
            } else if (!this.moveItemStackTo(stack, 0, 1, false)) {
                return ItemStack.EMPTY;
            }
            if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
            if (stack.getCount() == copy.getCount()) return ItemStack.EMPTY;
            slot.onTake(p, stack);
        }
        return copy;
    }

    @Override
    public boolean stillValid(Player p) {
        return p.getMainHandItem().has(ModComponents.GAMBLER_RUNE) || p.getOffhandItem().has(ModComponents.GAMBLER_RUNE);
    }

    @Override
    public void removed(Player p) {
        // закрыть окно во время вращения нельзя, чтобы "сбежать" от проигрыша: исход применяется сразу
        if (!p.level().isClientSide && progress.get() > 0) {
            finish();
        }
        super.removed(p);
        this.clearContainer(p, container);
    }
}
