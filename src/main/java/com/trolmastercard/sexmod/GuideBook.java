package com.trolmastercard.sexmod;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** The guide book every player gets once; bump VERSION to hand out a revised book to existing saves. */
@EventBusSubscriber(modid = Main.MODID)
public final class GuideBook {
    public static final int VERSION = 1;
    private static final String KEY = "sexmod_guide_version";

    private static final String[] PAGES = {
            "FAPCRAFT GUIDE\nRight-click a girl to open her menu.\nPick an action and pay the price on the button.\nG goes to the next scene stage, Shift ends it.",
            "YOUR GIRL\nFollow me makes her yours.\nShe follows and fights nearby mobs.\nStop following sends her home.\nGo home teleports her home.\nSet new home moves it here.",
            "EQUIPMENT\nOpen her menu, then Equipment.\nWeapon, bow, helmet, chestplate, leggings, boots.\nShe uses the weapon up close and the bow at range.\nIf she goes down, heal her to full to get her up.",
            "COURTING\nJenny takes emeralds, pearls, diamonds or gold.\nLuna wants fish.\nSome girls have their own menu.",
            "HORNY POTION\nMundane potion plus a poppy.\nGirls skip the payment while it lasts.",
            "OTHER ITEMS\nAllies Lamp: summon Allie, three wishes.\nFind it in dungeon, mineshaft, pyramid and mansion chests.\nLuna's rod: a fishing rod with 64 uses.",
            "WORLD\nGirls live in houses: Jenny in plains and forests, Ellie in taigas and dark forests, Bia in birch forests, Luna on the ocean.\nSlime girls roam swamps, bees roam forests.",
            "CONFIG\nconfig/sexmod-common.toml: house generation, skin loading, flying."
    };

    private GuideBook() {}

    public static ItemStack create() {
        List<Filterable<Component>> pages = new ArrayList<>();
        for (String page : PAGES) pages.add(Filterable.passThrough(Component.literal(page)));
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Fapcraft Guide"), "Fapcraft", 0, pages, true));
        return book;
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        Player player = event.getEntity();
        if (player.level().isClientSide()) return;
        var data = player.getPersistentData();
        if (data.getIntOr(KEY, 0) >= VERSION) return;
        data.putInt(KEY, VERSION);
        ItemStack book = create();
        if (!player.getInventory().add(book)) player.drop(book, false);
    }
}
