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
    public static final int VERSION = 3;
    private static final String KEY = "sexmod_guide_version";

    private static final String[] PAGES = {
            "FAPCRAFT GUIDE\nRight-click a girl to open her menu.\nPick an action and pay the price on the button.\nG goes to the next scene stage, Shift ends it.\nIn a scene, Jump finishes it once the meter is full.",
            "YOUR GIRL\nFollow me makes her yours.\nShe follows and fights nearby mobs.\nStop following sends her home.\nGo home: she throws a pearl and teleports home.\nSet new home moves it here.",
            "EQUIPMENT\nOpen her menu, then Equipment.\nWeapon, bow, helmet, chestplate, leggings, boots.\nShe uses the weapon up close and the bow at range.\nIf she goes down, heal her to full to get her up.",
            "COURTING\nJenny takes emeralds, pearls, diamonds or gold.\nLuna wants fish.\nSome girls have their own menu.\nA girl that wants something from you asks first: answer with the buttons in chat or /sexmod accept | decline.",
            "BEES AND SLIMES\nA bee may fly up and ask. After a scene she may take to you: only then she follows, has a home and keeps a chest for you.\nA pregnant slime girl asks too; the child grows into a new slime girl.",
            "HORNY POTION\nMundane potion plus a poppy.\nGirls skip the payment while it lasts.\nDrinking it lets you pick a girl to become. L opens your wardrobe while transformed. /sexmod revert turns you back.",
            "GALATH\nA rare winged succubus: wild ones replace some wither skeleton and blaze spawns in the Nether. She fights with energy balls, guards and her sword.\nHit her energy balls back at her, or wear her down: she falls and yields. Walk up and right-click her to accept her surrender and get her coin.",
            "GALATH'S COIN\nHold use on the coin for four seconds to call her; use it on her to send her back.\nHer menu: cowgirl, anal, bed and ride. While riding, look to steer, Jump boosts (three charges), Shift gets off.\nWake up in the morning with her coin and she waits by the bed and asks.",
            "WILD GALATH\nA wild Galath may hover, then swoop at a lone player on the ground. If she catches you the scene runs and a card shows WASD keys: press the key it shows to fill the bar and get away. Held to the end it is not survivable.\nA knocked-out Galath is tamed by right-clicking her.",
            "KOBOLDS\nSmall reptilian tribes. A tribe egg makes four; the dragon staff names and claims a tribe and sends its members to follow, fell trees, mine and gather. They work by day and sleep at night.\nA kobold asks three gold ingots and an iron pickaxe; only her master gets the mating press, which ends with an egg that hatches into the tribe.",
            "GOBLINS\nRight-click a goblin to pick her up (one at a time). Hold G with her on your shoulder: left throws her, right then up is paizuri, right then down is anal.\nA queen sends thieves after the gold in your pockets: catch the runner within 3.5 blocks and choose use her or take your stuff back. /locatenearestgoblinlair finds a lair; walk into a throne room and the queen and her guards take you.",
            "MANGLELIE\nA wild Manglelie runs from players, but runs to a Galath who has none. A Galath with one carries her on her head; her coin remembers her and her menu offers the threesome. Hits on the little one go to Galath.",
            "CUSTOM MODELS\nPut a pack (a folder with an assets directory, or a zip) in sexmod/custom_models. It is mounted on top of the mod's own models and textures. /models lists the packs and reloads them.\nA server may offer packs: /whitelistserver tells you what that means, /whitelistserver confirm allows it. /setmodelcode pastes a wardrobe code.",
            "OTHER ITEMS\nAllies Lamp: summon Allie, three wishes.\nFind it in dungeon, mineshaft, pyramid and mansion chests.\nLuna's rod: a fishing rod with 64 uses.\nGirl wand: right-click a girl to hide or show parts of her model, left-click to copy her wardrobe code, Paste in the wardrobe to use one.",
            "WORLD\nGirls live in houses: Jenny in plains and forests, Ellie in taigas and dark forests, Bia in birch forests, Luna on the ocean.\nSlime girls roam swamps, bees roam forests.",
            "CONFIG AND COMMANDS\nconfig/sexmod-common.toml: house generation, skin loading, flying.\nsexmod-client.toml and /futa true|false: Galath's futa bones.\nPut steve.png (wide arms) or alex.png (slim) in sexmod/player_skin/ to use that skin on the characters during scenes."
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
