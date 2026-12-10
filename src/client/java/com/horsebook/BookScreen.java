package com.horsebook;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/**
 * Base commune des pages du carnet : le livre (couverture, 2 pages, reliure),
 * les onglets marque-pages, les coins repliés pour tourner les pages
 * (avec son et petite animation) et des boutons au style « papier ».
 * Règle de mise en page : rien n'est dessiné sur la reliure, chaque texte reste dans sa page.
 */
public abstract class BookScreen extends Screen {

    // Palette du livre
    public static final int COVER = 0xFF4F7A3A, COVER_DARK = 0xFF2F4A22, GOLD = 0xFFC9A227;
    public static final int PAGE = 0xFFF2E6C4, PAGE_DARK = 0xFFE4D3A6, DASH = 0xFFCDB98A;
    public static final int INK = 0xFF3B2A1A, INK_LIGHT = 0xFF6B573F, RED = 0xFFA8321E, GREEN = 0xFF3E7A2A;
    public static final int BTN = 0xFFDCC99A, BTN_HOVER = 0xFFEADBB0, BTN_BORDER = 0xFF8A7350;
    public static final int SILVER = 0xFF9AA0A6, FAV = 0xFFC2407A;

    /** Les sections du carnet, dans l'ordre où on tourne les pages. */
    public enum Section {
        FRONT_COVER, COVER, GUIDE_TITLE, GUIDE, BOOK_TITLE, COLLECTION, OTHERS, LIST, BREEDING_TITLE, BREEDING, STATS_TITLE, STATS, ARCHIVES_TITLE, ARCHIVES, SETTINGS_TITLE, SETTINGS, BACK_COVER;

        Section tab() {
            return switch (this) {
                case GUIDE_TITLE, GUIDE -> COVER;
                case BOOK_TITLE, OTHERS -> COLLECTION;
                case STATS_TITLE -> STATS;
                case BREEDING_TITLE -> BREEDING;
                case ARCHIVES_TITLE -> ARCHIVES;
                case SETTINGS_TITLE -> SETTINGS;
                default -> this;
            };
        }
    }

    static final Section[] TABS = {Section.COVER, Section.COLLECTION, Section.LIST, Section.BREEDING, Section.STATS, Section.ARCHIVES, Section.SETTINGS};
    private static final int[] TAB_ICONS = {HorsePixelArt.ICON_BOOK, -1, HorsePixelArt.ICON_LIST, HorsePixelArt.ICON_HEART, HorsePixelArt.ICON_CHART, HorsePixelArt.ICON_CHEST, HorsePixelArt.ICON_GEAR};

    public static Screen open(Section s) {
        return switch (s) {
            case FRONT_COVER -> new FrontCoverScreen();
            case BACK_COVER -> new BackCoverScreen();
            case GUIDE_TITLE -> new PartTitleScreen(true);
            case BOOK_TITLE -> new PartTitleScreen(false);
            case COVER -> new CoverScreen();
            case GUIDE -> new GuideScreen(0);
            case COLLECTION -> new CollectionScreen();
            case OTHERS -> new OthersScreen();
            case LIST -> new RecordListScreen(RecordListScreen.Mode.ACTIVE, null);
            case BREEDING -> new BreedingScreen();
            case ARCHIVES -> new RecordListScreen(RecordListScreen.Mode.ARCHIVE, null);
            case SETTINGS -> new SettingsScreen();
            case STATS -> new StatsScreen();
            case STATS_TITLE -> new PartTitleScreen(PartTitleScreen.Kind.STATS);
            case BREEDING_TITLE -> new PartTitleScreen(PartTitleScreen.Kind.BREEDING);
            case ARCHIVES_TITLE -> new PartTitleScreen(PartTitleScreen.Kind.ARCHIVES);
            case SETTINGS_TITLE -> new PartTitleScreen(PartTitleScreen.Kind.SETTINGS);
        };
    }

    protected static final int S_NORMAL = 0, S_DANGER = 1, S_TAB = 2, S_HIDDEN = 3, S_CORNER_NEXT = 4, S_CORNER_PREV = 5, S_ACTIVE = 6, S_LINK = 7, S_CYCLE = 8, S_ICON = 9, S_RIBBON = 10, S_ARROW_NEXT = 11, S_ARROW_PREV = 12, S_HEART = 13;

    private static class Deco {
        Button button;
        Supplier<String> label;
        int style;
        int tab;
        int icon = -1;
        java.util.function.IntConsumer step; // sélecteurs : +1 / -1
        Supplier<String> tip;                // info-bulle qui suit la valeur affichée (ex. nom complet d'une abréviation)
    }

    /** Info-bulle qui change avec le bouton (ex. « Taches bl. » → « Taches blanches »). Vide = pas d'info-bulle. */
    protected void tip(Button b, Supplier<String> text) {
        for (Deco d : decos) if (d.button == b) d.tip = text;
    }


    /** Dernière section ouverte (gardée même après avoir quitté le jeu). Collection par défaut. */
    private static Section lastSection = Section.COLLECTION;

    public static Section lastSection() {
        return lastSection;
    }

    /** Pages qu'on peut choisir comme « page de départ » dans les paramètres. */
    public static final Section[] START_PAGES = {Section.FRONT_COVER, Section.COVER, Section.GUIDE, Section.COLLECTION, Section.OTHERS,
            Section.LIST, Section.BREEDING, Section.STATS, Section.ARCHIVES, Section.SETTINGS, Section.BACK_COVER};

    /** Page où s'ouvre le carnet avec la touche : la page choisie, ou la dernière ouverte. */
    public static Section startSection() {
        Settings s = Settings.get();
        if (s.fixedPage) {
            try {
                return Section.valueOf(s.fixedSection);
            } catch (IllegalArgumentException ignored) {
            }
        }
        return lastSection;
    }

    public static String sectionName(Section s) {
        return switch (s) {
            case FRONT_COVER -> L.t("page.front_cover");
            case BACK_COVER -> L.t("page.back_cover");
            case COVER -> L.t("toc.title");
            case GUIDE -> L.t("toc.part_guide");
            default -> L.t("toc." + s.name().toLowerCase());
        };
    }

    /** À la déconnexion / sauvegarde : le livre se rouvrira sur la Collection. */
    public static void resetLastSection() {
        lastSection = Section.COLLECTION;
    }

    protected final Screen parent;
    private final List<Deco> decos = new ArrayList<>();
    private final List<EditBox> fields = new ArrayList<>();
    private Button cornerNext, cornerPrev;

    protected int bx, by, bw, bh;          // livre
    protected int leftX, rightX, pageW;    // pages (zones de contenu)
    protected int top, bottom;

    // Animation de page (partagée entre écrans, pour qu'elle continue sur la nouvelle page)
    private static long flipStart = 0;
    /** Depuis une couverture : le son de la page, sans l'animation (le livre s'ouvre). */
    private static boolean flipSoundOnly = false;
    private static int flipDir = 0;
    private static int flipCount = 1;
    private static int flipSoundsPlayed = 0;
    private static final long FLIP_MS = 260, FLIP_FAST_MS = 110;

    protected BookScreen(Screen parent) {
        super(Component.literal(L.t("title")));
        this.parent = parent;
    }

    protected abstract Section section();

    /** Couvertures : le livre est fermé (une seule « page », pas d'onglets). */
    protected boolean closedBook() {
        return false;
    }

    protected int coverX, coverW;

    protected abstract void initPage();

    /** Dessin de la page, sous les boutons et les champs. */
    protected abstract void drawPage(GuiGraphicsExtractor g, int mouseX, int mouseY);

    /** Une sous-page (fiche, robe…) ne fait pas tourner les sections avec les coins. */
    protected boolean isSubPage() {
        return parent != null;
    }

    // Pagination interne (liste…) : les coins tournent d'abord ces pages-là
    protected int internalPageCount() { return 1; }
    protected int internalPage() { return 0; }
    protected void setInternalPage(int p) { }

    @Override
    protected final void init() {
        Notebook.invalidate(); // sécurité : à chaque page, les listes rangées du carnet sont refaites une fois
        // les animations de la page ne commencent qu'une fois la page tournée
        if (!openedSet) {
            openedSet = true;
            openedAt = flipEnd();
            // page traversée pendant un feuilletage : elle s'affiche directement terminée (cartes retournées,
            // jauges pleines), sinon on ne verrait que des dos de cartes pendant son court passage
            if (chainTarget != null) openedAt = System.currentTimeMillis() - 60_000;
        }
        decos.clear();
        fields.clear();
        toggles.clear();
        bw = Math.min(460, this.width - 64);
        bh = Math.min(250, this.height - 12);
        bx = (this.width - bw) / 2 - 14;
        by = (this.height - bh) / 2;
        int mid = bx + bw / 2;
        leftX = bx + 16;
        pageW = mid - 12 - leftX;
        rightX = mid + 12;
        top = by + 14;
        bottom = by + bh - 14;

        coverW = bw / 2 + 24;
        coverX = (this.width - coverW) / 2;
        if (closedBook()) {
            // Une flèche dorée posée à côté du livre ; pas de flèche là où il n'y a plus de page
            cornerNext = null;
            cornerPrev = null;
            if (section() == Section.FRONT_COVER) {
                add(coverX + coverW - 17, by + bh + 6, 34, 20, () -> "", () -> turn(1), S_ARROW_NEXT)
                        .button.setMessage(L.c("page.open"));
            } else {
                add(coverX - 17, by + bh + 6, 34, 20, () -> "", () -> turn(-1), S_ARROW_PREV)
                        .button.setMessage(L.c("page.prev"));
            }
            if (!isSubPage()) lastSection = section();
            initPage();
            updateCorners();
            return;
        }
        for (int i = 0; i < TABS.length; i++) {
            Section t = TABS[i];
            Deco d = add(bx + bw - 2, by + 12 + i * 27, 34, 24, () -> "", () -> goTo(t, 1), S_TAB);
            d.tab = i;
            d.button.setMessage(L.c("tab." + t.name().toLowerCase()));
        }
        cornerNext = add(bx + bw - 7 - 20, by + bh - 7 - 20, 20, 20, () -> "", () -> turn(1), S_CORNER_NEXT).button;
        cornerNext.setMessage(L.c("page.next"));
        cornerPrev = add(bx + 7, by + bh - 7 - 20, 20, 20, () -> "", () -> turn(-1), S_CORNER_PREV).button;
        cornerPrev.setMessage(L.c("page.prev"));
        if (!isSubPage()) lastSection = section();
        initPage();
        updateCorners();
        if (wantsPageClicks()) {
            // deux grandes zones invisibles (une par page), ajoutées en dernier :
            // les vrais boutons passent avant, le reste du clic va à onPageClick
            for (int px : new int[]{leftX, rightX}) {
                PaperButton area = clickArea(px, top, pageW, bottom - top, b -> onPageClick(b.clickX, b.clickY));
                area.silent = true;
            }
        }
    }

    /** Vrai pour les pages qui ont des dessins cliquables (guide, statistiques…). */
    protected boolean wantsPageClicks() {
        return false;
    }

    // ---------- fermeture différée (on laisse l'animation se jouer sur la page) ----------

    private long closeAt = 0;
    private Runnable closeAction;

    /** Ferme la page dès la fin de l'animation en cours (les clics sont ignorés en attendant). */
    protected void closeAfterEffect(Runnable action) {
        closeAt = System.currentTimeMillis() + FX_MS;
        closeAction = action;
        holdStamp = true;
    }

    @Override
    public void tick() {
        super.tick();
        // feuilletage : dès que la feuille de cette page est passée, on tourne la suivante
        if (chainTarget != null && this.minecraft.gui.screen() == this) {
            long since = System.currentTimeMillis() - flipStart;
            if (since > chainPer + 1500) chainTarget = null;           // feuilletage abandonné (livre fermé…)
            else if (since >= chainPer) chainStep();
        }
        if (closeAt > 0 && System.currentTimeMillis() >= closeAt) {
            closeAt = 0;
            holdStamp = false;
            fxType = 0;
            Runnable a = closeAction;
            closeAction = null;
            if (a != null) {
                startFlip(-1);
                a.run();
            }
        }
    }

    /** Clic gauche sur la page, hors des boutons (dessins cliquables, graphiques…). */
    protected boolean onPageClick(double mx, double my) {
        return false;
    }


    /** À appeler quand la pagination interne change. */
    protected void updateCorners() {
        if (cornerNext == null || cornerPrev == null) return;
        Section s = section();
        boolean internalNext = internalPage() < internalPageCount() - 1;
        boolean internalPrev = internalPage() > 0;
        cornerNext.visible = internalNext || !isSubPage();
        cornerPrev.visible = internalPrev || !isSubPage();
    }

    private void turn(int dir) {
        chainTarget = null; // un clic sur le coin arrête le feuilletage en cours
        flipSoundOnly = closedBook();
        int p = internalPage() + dir;
        if (p >= 0 && p < internalPageCount()) {
            startFlip(dir);
            setInternalPage(p);
            updateCorners();
            return;
        }
        if (isSubPage()) return;
        int next = section().ordinal() + dir;
        if (next < 0 || next >= Section.values().length) {
            // Avant la 1re ou après la 4e de couverture : on ferme le livre
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PUT, 1.0F, 1.0F));
            Notebook.saveIfDirty();
            this.minecraft.gui.setScreen(null);
            return;
        }
        Section target = Section.values()[next];
        Screen s = open(target);
        // En revenant en arrière sur une liste, on arrive à sa dernière page
        if (dir < 0 && s instanceof BookScreen b) b.openAtEnd = true;
        startFlip(dir);
        this.minecraft.gui.setScreen(s);
    }

    protected boolean openAtEnd = false;

    protected void goTo(Section t, int dir) {
        if (t == section() && !isSubPage()) return;
        if (riffleTo(t, 0)) return;
        chainTarget = null;
        flipSoundOnly = closedBook();
        int dist = Math.abs(t.ordinal() - section().ordinal());
        startFlip(t.ordinal() >= section().ordinal() ? dir : -dir, Math.max(1, dist));
        this.minecraft.gui.setScreen(open(t));
    }

    // ---------- feuilletage page par page ----------
    /** Section et page intérieure où le feuilletage doit s'arrêter (null = pas de feuilletage en cours). */
    private static Section chainTarget = null;
    private static int chainPage = 0;
    private static int chainDir = 1;
    private static long chainPer = 150;

    /**
     * Feuillette jusqu'à une section (et une de ses pages intérieures, ex. une double page du Guide) :
     * chaque page entre les deux s'ouvre vraiment, très brièvement, l'une après l'autre.
     * Renvoie false si ce n'est pas possible (animation désactivée, livre fermé, ou 1 seule page à tourner) :
     * l'appelant tourne alors la page comme avant.
     */
    protected boolean riffleTo(Section t, int page) {
        if (!Settings.get().pageAnimation || closedBook()) return false;
        int dSec = t.ordinal() - section().ordinal();
        int dir = dSec != 0 ? Integer.signum(dSec) : Integer.signum(page - internalPage());
        if (dir == 0) return false;
        // nombre de pages à tourner (à peu près) : pour la vitesse du feuilletage
        int steps = dSec == 0 ? Math.abs(page - internalPage())
                : Math.abs(dSec) + (dir > 0 ? page + (internalPageCount() - 1 - internalPage()) : internalPage() + 1);
        if (steps <= 1) return false;
        chainTarget = t;
        chainPage = page;
        chainDir = dir;
        chainPer = Math.max(90, Math.min(170, 1000 / steps));
        chainStep();
        return true;
    }

    /** Tourne une page vers la cible (une page intérieure, ou la section suivante). */
    private void chainStep() {
        if (chainTarget == null) return;
        Section here = section();
        int p = internalPage();
        boolean sameSection = here == chainTarget && !isSubPage();
        if (sameSection && p == chainPage) {         // arrivé
            chainTarget = null;
            return;
        }
        int innerDir = sameSection ? Integer.signum(chainPage - p) : chainDir;
        int np = p + innerDir;
        if (!isSubPage() && np >= 0 && np < internalPageCount()) {
            // page intérieure (Guide, Statistiques, Paramètres…)
            boolean arrives = sameSection && np == chainPage;
            if (arrives) chainTarget = null;
            startFlip(innerDir, 1);
            flipPerMs = chainPer;
            setInternalPage(np);
            updateCorners();
            if (!arrives) openedAt = System.currentTimeMillis() - 60_000; // page traversée : déjà prête
            else openedAt = flipEnd();
            return;
        }
        int next = here.ordinal() + chainDir;
        if (next < 0 || next >= Section.values().length) {
            chainTarget = null;
            return;
        }
        Section s = Section.values()[next];
        Screen screen = open(s);
        if (chainDir < 0 && screen instanceof BookScreen b) b.openAtEnd = true; // en arrière : on arrive à sa dernière page
        startFlip(chainDir, 1);
        flipPerMs = chainPer;
        this.minecraft.gui.setScreen(screen);
        // arrivé sur la bonne page ? Alors c'est fini, et cette page joue ses animations d'ouverture
        if (screen instanceof BookScreen b && s == chainTarget && b.internalPage() == chainPage) {
            chainTarget = null;
            b.openedAt = flipEnd();
        }
    }

    public static void startFlip(int dir) {
        startFlip(dir, 1);
    }

    /** Tourne « count » pages d'affilée (saut par le sommaire, un onglet, un ruban ou un lien). */
    public static void startFlip(int dir, int count) {
        Minecraft mc = Minecraft.getInstance();
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.0F, 1.0F));
        boolean soundOnly = flipSoundOnly;
        flipSoundOnly = false;
        long now = System.currentTimeMillis();
        if (!Settings.get().pageAnimation || soundOnly) {
            flipCount = 1;
            flipSoundsPlayed = 1;
            return;
        }
        long running = now - flipStart;
        int remaining = 0;
        if (flipDir == dir && running < flipTotal()) {
            // clics rapides pendant l'animation : les pages qui restaient à tourner s'ajoutent aux nouvelles,
            // comme ça la page du dessous reste blanche jusqu'à la dernière feuille
            remaining = flipCount - (int) (running / flipPer()) - 1;
        }
        flipCount = Math.max(1, Math.min(6, count + Math.max(0, remaining)));
        flipPerMs = flipCount == 1 ? FLIP_MS : FLIP_FAST_MS;
        flipSoundsPlayed = 1;
        flipStart = now;
        flipDir = dir;
    }

    // ---------- molette ----------

    /** Les pages qui défilent répondent ici (amount > 0 = vers le haut). */
    protected boolean onScroll(double mouseX, double mouseY, double amount) {
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        // molette sur un sélecteur : vers le haut = choix précédent, vers le bas = suivant
        for (Deco d : decos) {
            Button b = d.button;
            if (d.step == null || !b.visible || !b.active || scrollY == 0) continue;
            if (mouseX >= b.getX() && mouseX < b.getX() + b.getWidth() && mouseY >= b.getY() && mouseY < b.getY() + b.getHeight()) {
                d.step.accept(scrollY > 0 ? -1 : 1);
                this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.6F, 0.3F));
                return true;
            }
        }
        if (onScroll(mouseX, mouseY, scrollY)) return true;
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    // ---------- création de boutons ----------

    private Deco add(int x, int y, int w, int h, Supplier<String> label, Runnable action, int style) {
        Deco d = new Deco();
        d.label = label;
        d.style = style;
        d.button = this.addRenderableWidget(new PaperButton(x, y, w, h, b -> action.run(), (g, b, mx, my) -> paint(g, d, mx, my)));
        decos.add(d);
        return d;
    }

    /** Petit bouton avec une icône pixel (HorsePixelArt.ICON_...). */
    protected Button iconButton(int x, int y, int w, int h, int icon, Runnable action) {
        Deco d = add(x, y, w, h, () -> "", action, S_ICON);
        d.tab = icon;
        return d.button;
    }

    /** Lien texte vert souligné (sommaire…). */
    protected Button link(int x, int y, int w, int h, Supplier<String> label, Runnable action) {
        return add(x, y, w, h, label, action, S_LINK).button;
    }

    /** Sélecteur « ‹ valeur › » : clic sur ‹ = précédent, ailleurs = suivant ; la molette marche aussi. */
    protected Button cycle(int x, int y, int w, int h, Supplier<String> label, java.util.function.IntConsumer step) {
        Deco d = new Deco();
        d.label = label;
        d.style = S_CYCLE;
        d.step = step;
        // clic sur la flèche ‹ (à gauche) = choix précédent ; ailleurs = choix suivant
        PaperButton pb = new PaperButton(x, y, w, h, b -> step.accept(((PaperButton) b).clickX < b.getX() + 16 ? -1 : 1),
                (g, b, mx, my) -> paint(g, d, mx, my));
        d.button = this.addRenderableWidget(pb);
        decos.add(d);
        return d.button;
    }

    protected Button button(int x, int y, int w, int h, Supplier<String> label, Runnable action) {
        return add(x, y, w, h, label, action, S_NORMAL).button;
    }

    protected Button button(int x, int y, int w, int h, String label, Runnable action) {
        return button(x, y, w, h, () -> label, action);
    }

    /** Bouton qui apparaît « enfoncé » (vert) quand active.get() est vrai. */
    protected Button toggle(int x, int y, int w, int h, Supplier<String> label, Supplier<Boolean> on, Runnable action) {
        Deco d = add(x, y, w, h, label, action, S_ACTIVE);
        d.tab = 0;
        toggles.add(new Object[]{d, on});
        return d.button;
    }

    private final List<Object[]> toggles = new ArrayList<>();

    protected Button dangerButton(int x, int y, int w, int h, Supplier<String> label, Runnable action) {
        return add(x, y, w, h, label, action, S_DANGER).button;
    }

    /** Zone cliquable invisible qui reçoit le bouton (pour lire la position de la souris). */
    protected PaperButton clickArea(int x, int y, int w, int h, java.util.function.Consumer<PaperButton> action) {
        Deco d = new Deco();
        d.label = () -> "";
        d.style = S_HIDDEN;
        PaperButton pb = new PaperButton(x, y, w, h, b -> action.accept((PaperButton) b), (g, b, mx, my) -> { });
        d.button = this.addRenderableWidget(pb);
        decos.add(d);
        return pb;
    }

    /** Coeur cliquable pour mettre une monture en favori (avec coeurs et cri de l'animal). */
    protected Button favoriteHeart(int x, int y, HorseRecord r, Runnable after) {
        Deco d = new Deco();
        d.label = () -> "";
        d.style = S_HEART;
        d.button = this.addRenderableWidget(new PaperButton(x, y, 16, 14, b -> {
            r.favorite = !r.favorite;
            Notebook.markDirty();
            if (r.favorite) celebrate(r, x + 8, y + 4);
            else grumble(r, x + 8, y + 4);
            if (after != null) after.run();
        }, (g, b, mx, my) -> paint(g, d, mx, my)));
        decos.add(d);
        toggles.add(new Object[]{d, (Supplier<Boolean>) () -> r.favorite});
        d.button.setMessage(L.c("btn.favorite"));
        return d.button;
    }

    /** Coeurs qui s'envolent + cri de l'animal mis en favori. */
    protected void celebrate(HorseRecord r, int x, int y) {
        startFx(FX_FAVORITE, x, y, 0);
        fxHorse = r;
        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(ambientSound(r.species), 1.0F, 0.8F));
    }

    /** Retiré des favoris : l'animal se vexe (bruit de dégât) et des nuages sombres montent, comme un villageois en colère. */
    protected void grumble(HorseRecord r, int x, int y) {
        startFx(FX_UNFAVORITE, x, y, 0);
        fxHorse = r;
        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(hurtSound(r.species), 1.0F, 0.8F));
    }

    /** Petits coeurs + cri, quand on clique un animal dessiné dans le guide. */
    public void petAnimal(String species, int x, int y) {
        startFx(FX_PET, x, y, 0);
        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(ambientSound(species), 0.9F + (float) Math.random() * 0.3F, 0.7F));
    }

    /** Miettes de la couleur de l'aliment + bruit du cheval qui mange. */
    public void munch(int color, int x, int y) {
        startFx(FX_CRUMBS, x, y, color & 0xFFFFFF);
        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.HORSE_EAT, 0.9F + (float) Math.random() * 0.3F, 0.8F));
    }

    /** Clic sur l'éclair du guide : coup de tonnerre et étincelles. */
    public void zap(int x, int y) {
        startFx(FX_ZAP, x, y, 0);
        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.LIGHTNING_BOLT_THUNDER, 1.0F + (float) Math.random() * 0.2F, 0.35F));
        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.LIGHTNING_BOLT_IMPACT, 1.2F, 0.4F));
    }

    /** Robe pas encore trouvée : un petit « ? » gris qui monte et s'efface. */
    public void question(int x, int y) {
        startFx(FX_QUESTION, x, y, 0);
    }

    /** Monture disparue : un petit nuage blanc s'envole doucement, sans bruit. */
    public void soul(int x, int y) {
        startFx(FX_SOUL, x, y, 0);
    }

    private void startFx(int type, int x, int y, int color) {
        fxOwner = this;
        fxType = type;
        fxStart = System.currentTimeMillis();
        fxX = x; fxY = y; fxW = 0; fxH = 0;
        fxColor = color;
        fxDur = FX_MS;
    }

    static net.minecraft.sounds.SoundEvent hurtSound(String species) {
        return switch (species == null ? "" : species) {
            case "minecraft:donkey" -> SoundEvents.DONKEY_HURT;
            case "minecraft:mule" -> SoundEvents.MULE_HURT;
            case "minecraft:llama", "minecraft:trader_llama" -> SoundEvents.LLAMA_HURT;
            case "minecraft:camel", "minecraft:camel_husk" -> SoundEvents.CAMEL_HURT;
            case "minecraft:skeleton_horse" -> SoundEvents.SKELETON_HORSE_HURT;
            case "minecraft:zombie_horse" -> SoundEvents.ZOMBIE_HORSE_HURT;
            default -> SoundEvents.HORSE_HURT;
        };
    }

    static net.minecraft.sounds.SoundEvent ambientSound(String species) {
        return switch (species == null ? "" : species) {
            case "minecraft:donkey" -> SoundEvents.DONKEY_AMBIENT;
            case "minecraft:mule" -> SoundEvents.MULE_AMBIENT;
            case "minecraft:llama", "minecraft:trader_llama" -> SoundEvents.LLAMA_AMBIENT;
            case "minecraft:camel", "minecraft:camel_husk" -> SoundEvents.CAMEL_AMBIENT;
            case "minecraft:skeleton_horse" -> SoundEvents.SKELETON_HORSE_AMBIENT;
            case "minecraft:zombie_horse" -> SoundEvents.ZOMBIE_HORSE_AMBIENT;
            default -> SoundEvents.HORSE_AMBIENT;
        };
    }

    /** Bascule avec une icône pixel au lieu d'un texte. */
    protected Button iconToggle(int x, int y, int w, int h, int icon, Supplier<Boolean> on, Runnable action) {
        Button b = toggle(x, y, w, h, () -> "", on, action);
        for (Deco d : decos) if (d.button == b) d.icon = icon;
        return b;
    }

    /** Zone cliquable invisible : la page dessine elle-même le contenu. */
    protected Button hiddenButton(int x, int y, int w, int h, Runnable action) {
        return add(x, y, w, h, () -> "", action, S_HIDDEN).button;
    }

    /** Champ de texte sans bordure, souligné comme sur du papier. */
    protected EditBox field(int x, int y, int w, String value, int maxLength) {
        EditBox e = new EditBox(this.font, x, y, w, 12, Component.empty());
        e.setBordered(false);
        e.setTextShadow(false);
        e.setTextColor(INK);
        e.setMaxLength(maxLength);
        e.setValue(value == null ? "" : value);
        fields.add(e);
        return this.addRenderableWidget(e);
    }

    // ---------- rendu ----------

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        cutRegions.clear();
        statEase = ease(openedAt, 1200); // toutes les jauges du livre se remplissent à l'ouverture de la page
        super.extractBackground(g, mouseX, mouseY, delta);
        drawBook(g);
        drawPage(g, mouseX, mouseY);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        super.extractRenderState(g, mouseX, mouseY, delta);
        for (EditBox e : fields) {
            if (!e.visible) continue;
            g.fill(e.getX() - 1, e.getY() + 10, e.getX() + e.getWidth(), e.getY() + 11, e.isFocused() ? INK : DASH);
        }
        drawFlip(g);
        drawEffect(g);
        drawCutTooltip(g, mouseX, mouseY);
        // la fête continue même quand on tourne les pages : tampon (sur sa page), puis confettis devant
        Party party = Party.current;
        if (party != null) {
            party.pump();
            if (party.running()) {
                long dt = party.elapsed();
                if (party.stampSection == section() && !party.secret) drawPartyStamp(g, party, dt);
                party.drawConfetti(g, dt, this.width, this.height);
            }
        }
    }

    protected void drawPartyStamp(GuiGraphicsExtractor g, Party party, long dt) {
        int[] inks = {0x2F7A3A, 0x2F7A3A, 0x2E5FA8, 0x7A3E8E, 0x8A5A2E, 0x2E7A78, 0xA8321E};
        int ink = inks[Math.max(0, Math.min(inks.length - 1, party.partyLevel))];
        drawStamp(g, L.t("stamp.party" + party.partyLevel), ink, dt, party.partyLength,
                leftX + pageW / 2, (top + bottom) / 2, 2.4f);
    }

    /**
     * Tampon encré, penché : il tombe sur la page, reste posé jusqu'à hideAt (ms), puis l'encre s'efface.
     * hideAt = Long.MAX_VALUE : il reste. maxScale = taille maximale.
     */
    protected void drawStamp(GuiGraphicsExtractor g, String word, int ink, long dt, long hideAt, int cx, int cy, float maxScale) {
        long drop = 350;
        if (dt < drop - 150) return;
        // le texte est coupé en 2 lignes, à l'espace le plus proche du milieu
        String l1 = word, l2 = "";
        int best = -1;
        for (int i = 0; i < word.length(); i++) {
            if (word.charAt(i) == ' ' && (best < 0 || Math.abs(i - word.length() / 2) < Math.abs(best - word.length() / 2))) best = i;
        }
        if (best > 0) {
            l1 = word.substring(0, best);
            l2 = word.substring(best + 1);
        }
        int tw = Math.max(this.font.width(l1), this.font.width(l2));
        int lines = l2.isEmpty() ? 1 : 2;
        float base = Math.min(maxScale, (pageW + 10) / (float) (tw + 12));
        float scale;
        int alpha;
        if (dt < drop) {                                   // il tombe
            float p = (dt - (drop - 150)) / 150f;
            scale = base * (1.6f - 0.6f * p);
            alpha = (int) (120 + 135 * p);
        } else if (dt < hideAt) {                     // il reste posé pendant toute la fête
            scale = base;
            alpha = 255;
        } else {                                           // puis l'encre s'efface
            float p = Math.min(1f, (dt - hideAt) / 600f);
            scale = base;
            alpha = (int) (255 * (1 - p));
        }
        if (alpha <= 0) return;
        int c = alpha << 24 | ink;
        g.pose().pushMatrix();
        g.pose().translate(cx, cy);
        g.pose().rotate(-0.21f);
        g.pose().scale(scale);
        int hw = tw / 2 + 6, hh = lines == 1 ? 8 : 13;
        frame(g, -hw, -hh, hw * 2, hh * 2, c);
        frame(g, -hw + 2, -hh + 2, hw * 2 - 4, hh * 2 - 4, c);
        int ty = lines == 1 ? -4 : -9;
        for (String line : lines == 1 ? new String[]{l1} : new String[]{l1, l2}) {
            int lw = this.font.width(line);
            g.text(this.font, line, -lw / 2, ty, c, false);
            g.text(this.font, line, -lw / 2 + 1, ty, c, false); // en gras
            ty += 10;
        }
        g.pose().popMatrix();
    }

    // ---------- textes coupés « … » : le texte complet s'affiche au survol ----------

    private final java.util.Map<String, String> cutTexts = new java.util.HashMap<>();
    private record CutRegion(int x, int y, int w, int h, String full) { }
    private final List<CutRegion> cutRegions = new ArrayList<>();

    // ---------- cartes de collection (Ma collection et Autres montures) ----------

    /**
     * Carte « enchantée » (comme un objet enchanté dans Minecraft) : des reflets violets
     * traversent doucement la carte en diagonale. Sans animation : reflet fixe.
     */
    protected void shinyCard(GuiGraphicsExtractor g, int x, int y, int w, int h, long now, int seed) {
        if (!Settings.get().shinyAnimation) return; // animation désactivée : juste le fond doré
        int period = w + 20;                    // les reflets traversent toute la carte, petite ou grande
        int shift = (int) ((now / 45 + seed * 7L) % period);
        for (int r = 1; r < h - 1; r++) {
            // deux bandes en diagonale qui avancent : une large et douce, une fine et plus vive
            for (int band = 0; band < 2; band++) {
                int width = band == 0 ? 7 : 2;
                int alpha = band == 0 ? 0x38 : 0x60;
                int start = x + 1 + ((shift + r + band * period * 17 / 40) % period) - 10;
                int x0 = Math.max(x + 1, start), x1 = Math.min(x + w - 1, start + width);
                if (x1 > x0) g.fill(x0, y + r, x1, y + r + 1, alpha << 24 | (band == 0 ? 0xA070FF : 0xD8B8FF));
            }
        }
    }

    /** Dos de carte (avant qu'une case se retourne). */
    protected void cardBack(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, COVER_DARK);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, COVER);
        int cx = x + w / 2, cy = y + h / 2;
        for (int k = 0; k < 4; k++) g.fill(cx - k, cy - 3 + k, cx + k + 1, cy - 2 + k, GOLD);
        for (int k = 0; k < 3; k++) g.fill(cx - 2 + k, cy + 1 + k, cx + 3 - k, cy + 2 + k, GOLD);
    }

    /** Badge « Nouveau ! » : petite étoile dorée qui pulse dans le coin de la case. */
    protected void newBadge(GuiGraphicsExtractor g, int x, int y, long now) {
        boolean bright = (now / 300) % 2 == 0;
        int c = bright ? 0xFFF0D470 : GOLD;
        g.fill(x + 1, y, x + 6, y + 5, GOLD_DARK);
        g.fill(x + 2, y + 1, x + 5, y + 4, c);
        g.fill(x + 3, y + 1, x + 4, y + 3, 0xFFFFFFFF); // le « ! »
        g.fill(x + 3, y + 3, x + 4, y + 4, bright ? 0xFFFFFFFF : c);
    }

    /** Une info-bulle sur une petite zone dessinée (ex. le cadenas des stats fixes). */
    protected void tipRegion(int x, int y, int w, int h, String text) {
        cutRegions.add(new CutRegion(x, y, w, h, text));
    }

    /** Petit cadenas (5 × 7) : la stat est la même pour toutes les montures de cette espèce. */
    public static void lock(GuiGraphicsExtractor g, int x, int y, int c) {
        g.fill(x + 1, y, x + 4, y + 1, c);
        g.fill(x, y + 1, x + 1, y + 3, c);
        g.fill(x + 4, y + 1, x + 5, y + 3, c);
        g.fill(x, y + 3, x + 5, y + 7, c);
        g.fill(x + 2, y + 4, x + 3, y + 6, 0xFFF2E6C4); // le trou de la serrure
    }

    /** Couleur des stats fixes (bleu ardoise). */
    public static final int FIXED = 0xFF4A6A8E;

    private void noteCut(String shown, int x, int y, int w, int h) {
        String full = cutTexts.get(shown);
        if (full != null) cutRegions.add(new CutRegion(x, y, w, h, full));
    }

    private void drawCutTooltip(GuiGraphicsExtractor g, int mx, int my) {
        // 1) l'info-bulle d'un bouton (son texte est rangé dans le message du bouton)
        for (int i = decos.size() - 1; i >= 0; i--) {
            Button b = decos.get(i).button;
            if (!b.visible || mx < b.getX() || mx >= b.getX() + b.getWidth() || my < b.getY() || my >= b.getY() + b.getHeight()) continue;
            Deco d = decos.get(i);
            String msg = d.tip != null ? d.tip.get() : b.getMessage().getString();
            if (msg == null || msg.isEmpty()) continue;
            paperTooltip(g, msg, mx, my);
            return;
        }
        // 2) sinon, le texte complet d'un texte coupé « … »
        for (int i = cutRegions.size() - 1; i >= 0; i--) {
            CutRegion r = cutRegions.get(i);
            if (mx < r.x() || mx >= r.x() + r.w() || my < r.y() - 1 || my >= r.y() + r.h()) continue;
            paperTooltip(g, r.full(), mx, my);
            return;
        }
    }

    /** Info-bulle au style du livre : petite étiquette de papier clair. */
    private void paperTooltip(GuiGraphicsExtractor g, String full, int mx, int my) {
        {
            List<String> lines = wrap(full, 180);
            int w = 0;
            for (String l : lines) w = Math.max(w, this.font.width(l));
            int h = lines.size() * 10 + 4;
            int tx = Math.min(mx + 8, this.width - w - 10), ty = Math.max(4, my - h - 4);
            g.fill(tx - 1, ty - 1, tx + w + 7, ty + h + 1, BTN_BORDER);
            g.fill(tx, ty, tx + w + 6, ty + h, 0xFFF8EFD0);
            for (int k = 0; k < lines.size(); k++) g.text(this.font, lines.get(k), tx + 3, ty + 3 + k * 10, INK, false);
            return;
        }
    }

    private void drawBook(GuiGraphicsExtractor g) {
        if (closedBook()) return;
        g.fill(bx + 4, by + 4, bx + bw + 4, by + bh + 4, 0x66000000);
        g.fill(bx, by, bx + bw, by + bh, COVER_DARK);
        g.fill(bx + 1, by + 1, bx + bw - 1, by + bh - 1, COVER);
        int c = 7;
        g.fill(bx, by, bx + c, by + c, GOLD);
        g.fill(bx + bw - c, by, bx + bw, by + c, GOLD);
        g.fill(bx, by + bh - c, bx + c, by + bh, GOLD);
        g.fill(bx + bw - c, by + bh - c, bx + bw, by + bh, GOLD);
        g.fill(bx + 6, by + 6, bx + bw - 6, by + bh - 6, PAGE_DARK);
        g.fill(bx + 7, by + 7, bx + bw - 7, by + bh - 7, PAGE);
        for (int x = bx + 10; x < bx + bw - 10; x += 4) {
            g.fill(x, by + 9, x + 2, by + 10, DASH);
            g.fill(x, by + bh - 10, x + 2, by + bh - 9, DASH);
        }
        for (int y = by + 10; y < by + bh - 10; y += 4) {
            g.fill(bx + 9, y, bx + 10, y + 2, DASH);
            g.fill(bx + bw - 10, y, bx + bw - 9, y + 2, DASH);
        }
        int mid = bx + bw / 2;
        g.fill(mid - 8, by + 7, mid - 3, by + bh - 7, 0x10000000);
        g.fill(mid - 3, by + 7, mid - 1, by + bh - 7, 0x22000000);
        g.fill(mid - 1, by + 7, mid + 1, by + bh - 7, 0xFFCDBB8E);
        g.fill(mid + 1, by + 7, mid + 3, by + bh - 7, 0x22000000);
        g.fill(mid + 3, by + 7, mid + 8, by + bh - 7, 0x10000000);
    }

    /** Durée d'une feuille : 260 ms seule, 110 ms quand on en tourne plusieurs d'affilée, plus court en feuilletage. */
    private static long flipPerMs = 260;

    private static long flipPer() {
        return flipPerMs;
    }

    private static long flipTotal() {
        return flipPer() * flipCount;
    }

    private void drawFlip(GuiGraphicsExtractor g) {
        if (closedBook()) return;
        long all = System.currentTimeMillis() - flipStart;
        long per = flipPer();
        if (flipDir == 0 || all >= per * flipCount) return;
        int index = (int) (all / per);
        if (index >= flipSoundsPlayed) {
            flipSoundsPlayed = index + 1;
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.1F + 0.05F * index, 0.7F));
        }
        long dt = all % per;
        float t = dt / (float) per;
        int mid = bx + bw / 2;
        int full = bx + bw - 7 - mid;
        int w = (int) (full * (1 - t) * (1 - t));
        // Tant qu'il reste des pages à tourner, la page « dessous » est encore une page blanche :
        // on ne voit la vraie page qu'à la toute dernière feuille (pas d'éclair entre 2 pages)
        boolean last = index >= flipCount - 1;
        if (flipDir > 0) {
            if (!last) g.fill(mid, by + 7, mid + full, by + bh - 7, PAGE);
            if (w <= 0) return;
            g.fill(mid, by + 7, mid + w, by + bh - 7, PAGE);
            g.fill(mid + w - 3, by + 7, mid + w, by + bh - 7, PAGE_DARK);
            g.fill(mid + w, by + 7, Math.min(mid + w + 6, bx + bw - 7), by + bh - 7, 0x30000000);
        } else {
            if (!last) g.fill(mid - full, by + 7, mid, by + bh - 7, PAGE);
            if (w <= 0) return;
            g.fill(mid - w, by + 7, mid, by + bh - 7, PAGE);
            g.fill(mid - w, by + 7, mid - w + 3, by + bh - 7, PAGE_DARK);
            g.fill(Math.max(mid - w - 6, bx + 7), by + 7, mid - w, by + bh - 7, 0x30000000);
        }
    }

    private void paint(GuiGraphicsExtractor g, Deco d, int mx, int my) {
        Button b = d.button;
        if (!b.visible || d.style == S_HIDDEN) return;
        int x = b.getX(), y = b.getY(), w = b.getWidth(), h = b.getHeight();
        boolean hover = b.active && mx >= x && my >= y && mx < x + w && my < y + h;

        if (d.style == S_TAB) {
            boolean current = TABS[d.tab] == section().tab();
            int fill = current ? COVER : hover ? BTN_HOVER : BTN;
            int edge = current ? COVER_DARK : BTN_BORDER;
            for (int r = 0; r < h; r++) {
                int notch = Math.max(0, 5 - Math.abs(r - h / 2));
                g.fill(x, y + r, x + w - notch, y + r + 1, edge);
                if (r > 0 && r < h - 1) g.fill(x, y + r, x + w - notch - 1, y + r + 1, fill);
            }
            int ink = current ? PAGE : INK;
            int icon = TAB_ICONS[d.tab];
            if (icon < 0) HorsePixelArt.draw(g, x + 7, y + (h - 12) / 2, 1, 2, 2);
            else HorsePixelArt.icon(g, x + 11, y + (h - 9) / 2, icon, ink);
            return;
        }

        if (d.style == S_CORNER_NEXT || d.style == S_CORNER_PREV) {
            int s = hover ? 20 : 14;
            boolean next = d.style == S_CORNER_NEXT;
            int flapC = closedBook() ? 0xFF3E6230 : BTN, edgeC = closedBook() ? GOLD : BTN_BORDER;
            int ox = next ? x + w - s : x, oy = y + h - s;
            // Coin de page replié : rabat clair, bord en diagonale, ombre dessous
            for (int i = 0; i < s; i++) {
                if (next) {
                    int flap = s - 1 - i;
                    g.fill(ox, oy + i, ox + flap, oy + i + 1, flapC);
                    g.fill(ox + flap, oy + i, ox + flap + 1, oy + i + 1, edgeC);
                    g.fill(ox + flap + 1, oy + i, ox + s, oy + i + 1, 0x55000000);
                } else {
                    g.fill(ox, oy + i, ox + i, oy + i + 1, 0x55000000);
                    g.fill(ox + i, oy + i, ox + i + 1, oy + i + 1, edgeC);
                    g.fill(ox + i + 1, oy + i, ox + s, oy + i + 1, flapC);
                }
            }
            return;
        }

        if (d.style == S_HEART) {
            boolean on = false;
            for (Object[] tg : toggles) if (tg[0] == d) {
                @SuppressWarnings("unchecked")
                Supplier<Boolean> sup = (Supplier<Boolean>) tg[1];
                on = sup.get();
            }
            String[] heartPx = {".##.##.", "#######", "#######", ".#####.", "..###..", "...#..."};
            int sc = 2, ox = x + (w - 14) / 2, oy = y + (h - 12) / 2;
            for (int r = 0; r < heartPx.length; r++) {
                for (int c = 0; c < 7; c++) {
                    if (heartPx[r].charAt(c) != '#') continue;
                    boolean edge = r == 0 || c == 0 || c == 6 || heartPx[r - 1].charAt(c) == '.' || heartPx[r].charAt(Math.max(0, c - 1)) == '.' || heartPx[r].charAt(Math.min(6, c + 1)) == '.'
                            || r == heartPx.length - 1 || heartPx[r + 1].charAt(c) == '.';
                    int col = on ? (edge ? 0xFF8E2A55 : FAV) : (edge ? (hover ? FAV : INK_LIGHT) : (hover ? 0x40C2407A : 0));
                    if (col != 0) g.fill(ox + c * sc, oy + r * sc, ox + (c + 1) * sc, oy + (r + 1) * sc, col);
                }
            }
            if (on) g.fill(ox + 2 * sc, oy + sc, ox + 3 * sc, oy + 2 * sc, 0xFFF4B6CC); // reflet
            return;
        }

        if (d.style == S_ARROW_NEXT || d.style == S_ARROW_PREV) {
            // Flèche courbe qui invite à tourner la page (comme un coin qu'on soulève)
            boolean nxt = d.style == S_ARROW_NEXT;
            long t = System.currentTimeMillis();
            int bob = hover ? 0 : (int) Math.round(Math.sin(t / 300.0) * 1.5);
            String[] arc = {
                    "......#######.....",
                    "....##.......##...",
                    "...#...........#..",
                    "..#.............#.",
                    "..#.............#.",
                    "#####...........#.",
                    ".###...........#..",
                    "..#..........##...",
            };
            int sc = 2;
            int ox = x + (w - arc[0].length() * sc) / 2, oy = y + bob;
            for (int r = 0; r < arc.length; r++) {
                for (int c = 0; c < arc[r].length(); c++) {
                    if (arc[r].charAt(c) != '#') continue;
                    int cc = nxt ? arc[r].length() - 1 - c : c;   // la flèche suit le sens d'ouverture
                    int rr = arc.length - 1 - r;                // miroir haut/bas : la flèche suit le sens d'ouverture
                    int px = ox + cc * sc, py = oy + rr * sc;
                    g.fill(px + 1, py + 1, px + sc + 1, py + sc + 1, GOLD_DARK);
                    g.fill(px, py, px + sc, py + sc, hover ? GOLD_LIGHT : GOLD);
                }
            }
            return;
        }

        if (d.style == S_RIBBON) {
            int[] colors = {0xFFA8321E, 0xFF2E5FA8, 0xFF3E7A2A, 0xFF7A3E8E, 0xFF2E8E8A, 0xFFC9A227, 0xFF6B4423};
            int c = colors[d.tab % colors.length];
            int len = h - (hover ? 0 : 5);
            int dark = 0xFF000000 | ((c >> 16 & 0xFF) * 3 / 4) << 16 | ((c >> 8 & 0xFF) * 3 / 4) << 8 | (c & 0xFF) * 3 / 4;
            g.fill(x, y, x + w, y + len - 4, c);
            g.fill(x + w - 2, y, x + w, y + len - 4, dark);
            // bout en V
            for (int r = 0; r < 4; r++) {
                g.fill(x, y + len - 4 + r, x + w / 2 - r, y + len - 3 + r, c);
                g.fill(x + w / 2 + r, y + len - 4 + r, x + w, y + len - 3 + r, dark);
            }
            g.fill(x, y, x + w, y + 2, 0x55000000);
            return;
        }

        if (d.style == S_ICON) {
            g.fill(x, y, x + w, y + h, BTN_BORDER);
            g.fill(x + 1, y + 1, x + w - 1, y + h - 1, hover ? BTN_HOVER : BTN);
            HorsePixelArt.icon(g, x + (w - 9) / 2, y + (h - 9) / 2, d.tab, b.active ? INK : INK_LIGHT);
            return;
        }

        if (d.style == S_LINK) {
            String label = fit(d.label.get(), w);
            int color = hover ? 0xFF1F5A14 : GREEN;
            text(g, label, x, y + (h - 8) / 2, color);
            g.fill(x, y + (h - 8) / 2 + 9, x + this.font.width(label), y + (h - 8) / 2 + 10, color);
            return;
        }

        if (d.style == S_CYCLE) {
            g.fill(x, y, x + w, y + h, BTN_BORDER);
            g.fill(x + 1, y + 1, x + w - 1, y + h - 1, hover ? BTN_HOVER : BTN);
            g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, 0x22000000);
            // deux petites flèches cliquables : ‹ = précédent, › = suivant (s'éclairent au survol)
            boolean hl = hover && mx < x + 16, hr = hover && mx >= x + 16 && mx >= x + w - 16;
            g.fill(x + 1, y + 1, x + 15, y + h - 1, hl ? 0xFFF4E8C4 : 0x18000000);
            g.fill(x + w - 15, y + 1, x + w - 1, y + h - 1, hr ? 0xFFF4E8C4 : 0x18000000);
            g.fill(x + 15, y + 2, x + 16, y + h - 2, BTN_BORDER);
            g.fill(x + w - 16, y + 2, x + w - 15, y + h - 2, BTN_BORDER);
            text(g, "‹", x + 6, y + (h - 8) / 2, hl ? INK : INK_LIGHT);
            text(g, "›", x + w - 9, y + (h - 8) / 2, hr ? INK : INK_LIGHT);
            String label = fit(d.label.get(), w - 36);
            text(g, label, x + (w - this.font.width(label)) / 2, y + (h - 8) / 2, INK);
            return;
        }

        boolean on = false;
        if (d.style == S_ACTIVE) {
            for (Object[] t : toggles) {
                if (t[0] == d) {
                    @SuppressWarnings("unchecked")
                    Supplier<Boolean> sup = (Supplier<Boolean>) t[1];
                    on = sup.get();
                }
            }
        }
        int border = d.style == S_DANGER ? RED : on ? COVER_DARK : BTN_BORDER;
        int fill = !b.active ? 0xFFE9DFC4 : on ? (hover ? 0xFF6E9A56 : COVER) : hover ? BTN_HOVER : BTN;
        g.fill(x, y, x + w, y + h, border);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
        g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, 0x22000000);
        int color = !b.active ? INK_LIGHT : d.style == S_DANGER ? RED : on ? PAGE : INK;
        if (d.icon >= 0) {
            HorsePixelArt.icon(g, x + (w - 9) / 2, y + (h - 9) / 2, d.icon, color);
            return;
        }
        String label = fit(d.label.get(), w - 4);
        text(g, label, x + (w - this.font.width(label)) / 2, y + (h - 8) / 2, color);
    }

    // ---------- aides de dessin ----------

    protected void text(GuiGraphicsExtractor g, String s, int x, int y, int color) {
        g.text(this.font, s, x, y, color, false);
        if (s != null && s.endsWith("…")) noteCut(s, x, y, this.font.width(s), 9);
    }

    protected void centered(GuiGraphicsExtractor g, String s, int cx, int y, int color) {
        text(g, s, cx - this.font.width(s) / 2, y, color);
    }

    /** Texte aligné à droite (x = bord droit). */
    protected void right(GuiGraphicsExtractor g, String s, int x, int y, int color) {
        text(g, s, x - this.font.width(s), y, color);
    }

    /** Texte en petit (75 %). */
    protected void small(GuiGraphicsExtractor g, String s, int x, int y, int color) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(0.75f);
        g.text(this.font, s, 0, 0, color, false);
        g.pose().popMatrix();
        if (s != null && s.endsWith("…")) noteCut(s, x, y, (int) (this.font.width(s) * 0.75f), 7);
    }

    protected String fitSmall(String s, int maxWidth) {
        return fit(s, (int) (maxWidth / 0.75f));
    }

    protected String fit(String s, int maxWidth) {
        if (s == null) return "";
        if (this.font.width(s) <= maxWidth) return s;
        String dots = "…";
        String full = s;
        while (!s.isEmpty() && this.font.width(s + dots) > maxWidth) s = s.substring(0, s.length() - 1);
        if (cutTexts.size() > 500) cutTexts.clear();
        cutTexts.put(s + dots, full);
        return s + dots;
    }

    /** Découpe un texte en lignes qui tiennent dans maxWidth (gère les \n). */
    protected List<String> wrap(String s, int maxWidth) {
        List<String> lines = new ArrayList<>();
        for (String para : s.split("\n", -1)) {
            StringBuilder line = new StringBuilder();
            for (String word : para.split(" ")) {
                // en chinois il n'y a pas d'espaces : chaque caractère peut aller à la ligne
                List<String> pieces = splitCjk(word);
                for (int i = 0; i < pieces.size(); i++) {
                    String piece = pieces.get(i);
                    String test = line.isEmpty() ? piece : line + (i == 0 ? " " : "") + piece;
                    if (this.font.width(test) > maxWidth && !line.isEmpty()) {
                        lines.add(line.toString());
                        line = new StringBuilder(piece);
                    } else {
                        line = new StringBuilder(test);
                    }
                }
            }
            lines.add(line.toString());
        }
        return lines;
    }

    /** Vrai pour un caractère chinois / japonais / coréen (ou leur ponctuation pleine largeur). */
    static boolean isCjk(int c) {
        Character.UnicodeScript sc = Character.UnicodeScript.of(c);
        return sc == Character.UnicodeScript.HAN || sc == Character.UnicodeScript.HIRAGANA || sc == Character.UnicodeScript.KATAKANA
                || sc == Character.UnicodeScript.HANGUL || (c >= 0x3000 && c <= 0x303F) || (c >= 0xFF00 && c <= 0xFFEF);
    }

    /** Coupe un « mot » en morceaux : les caractères chinois un par un, le reste groupé. */
    static List<String> splitCjk(String word) {
        List<String> out = new ArrayList<>();
        StringBuilder run = new StringBuilder();
        for (int i = 0; i < word.length(); ) {
            int c = word.codePointAt(i);
            int len = Character.charCount(c);
            if (isCjk(c)) {
                if (!run.isEmpty()) {
                    out.add(run.toString());
                    run.setLength(0);
                }
                out.add(word.substring(i, i + len));
            } else {
                run.append(word, i, i + len);
            }
            i += len;
        }
        if (!run.isEmpty() || out.isEmpty()) out.add(run.toString());
        return out;
    }

    /** Paragraphe dans une page ; renvoie le y suivant. */
    protected int paragraph(GuiGraphicsExtractor g, String s, int x, int y, int w, int color, int lineH) {
        for (String line : wrap(s, w)) {
            text(g, line, x, y, color);
            y += lineH;
        }
        return y;
    }

    protected void title(GuiGraphicsExtractor g, String s, int x, int y, int width) {
        s = fit(s, width);
        centered(g, s, x + width / 2, y, INK);
        int w = Math.min(width, this.font.width(s) + 16);
        g.fill(x + (width - w) / 2, y + 10, x + (width + w) / 2, y + 11, DASH);
    }

    /** Étoile pixel : rank 1 = or, rank 2 = argent. */
    protected void star(GuiGraphicsExtractor g, int x, int y, int rank) {
        if (rank <= 0) return;
        int c = rank == 1 ? GOLD : rank == 2 ? SILVER : 0xFFB07A3A;
        g.fill(x + 3, y, x + 4, y + 2, c);
        g.fill(x, y + 2, x + 7, y + 3, c);
        g.fill(x + 1, y + 3, x + 6, y + 4, c);
        g.fill(x + 2, y + 4, x + 5, y + 5, c);
        g.fill(x + 1, y + 5, x + 3, y + 7, c);
        g.fill(x + 4, y + 5, x + 6, y + 7, c);
    }

    /** Petite flèche pixel (up = vers le haut). */
    protected void arrow(GuiGraphicsExtractor g, int cx, int y, boolean up, int color) {
        for (int i = 0; i < 3; i++) {
            int row = up ? y + i : y + 2 - i;
            g.fill(cx - i, row, cx + i + 1, row + 1, color);
        }
    }

    /** Petit coeur de favori. */
    protected void heart(GuiGraphicsExtractor g, int x, int y, int color) {
        g.fill(x + 1, y, x + 3, y + 1, color);
        g.fill(x + 4, y, x + 6, y + 1, color);
        g.fill(x, y + 1, x + 7, y + 3, color);
        g.fill(x + 1, y + 3, x + 6, y + 4, color);
        g.fill(x + 2, y + 4, x + 5, y + 5, color);
        g.fill(x + 3, y + 5, x + 4, y + 6, color);
    }

    /** Petit nuage sombre (particule de villageois en colère). */
    protected void cloud(GuiGraphicsExtractor g, int x, int y, int alpha, boolean dark) {
        if (alpha <= 0) return;
        int c1 = alpha << 24 | (dark ? 0x2E2E33 : 0x45454C), c2 = alpha << 24 | (dark ? 0x55555E : 0x6A6A74);
        String[] px = {".##..", "####.", "#####", ".###."};
        for (int r = 0; r < px.length; r++)
            for (int c = 0; c < 5; c++)
                if (px[r].charAt(c) == '#') g.fill(x + c, y + r, x + c + 1, y + r + 1, r == 0 || (r == 1 && c < 2) ? c2 : c1);
    }

    /** Moment où cette page a été ouverte. */
    protected long openedAt = System.currentTimeMillis();
    private boolean openedSet = false;

    /** Moment où l'animation de page en cours sera finie (ou maintenant s'il n'y en a pas). */
    protected static long flipEnd() {
        long now = System.currentTimeMillis();
        if (flipDir == 0 || !Settings.get().pageAnimation) return now;
        return Math.max(now, flipStart + flipTotal());
    }

    /** Facteur 0 → 1 appliqué aux barres et pourcentages (pour les faire « se remplir »). */
    protected float statEase = 1f;

    /** 0 → 1 en douceur, « ms » millisecondes après « since ». */
    protected static float ease(long since, long ms) {
        float t = Math.max(0f, Math.min(1f, (System.currentTimeMillis() - since) / (float) ms));
        return 1 - (1 - t) * (1 - t) * (1 - t);
    }

    /** Vrai si la valeur atteint le seuil « brillant » choisi dans les paramètres. */
    public static boolean isShiny(double pct) {
        return pct >= Settings.get().shinyThreshold;
    }

    /**
     * Texte « brillant » : encre dorée qui pulse doucement, halo vert,
     * et petites volutes vertes et dorées qui s'élèvent comme une fumée.
     */
    protected void shiny(GuiGraphicsExtractor g, String s, int x, int y) {
        int w = this.font.width(s);
        boolean anim = Settings.get().shinyAnimation;
        long t = System.currentTimeMillis();
        float pulse = anim ? (float) (0.5 + 0.5 * Math.sin(t / 320.0)) : 0.6f;
        int r = (int) (0xB0 + 0x3A * pulse), gr = (int) (0x82 + 0x3C * pulse), b = (int) (0x18 + 0x30 * pulse);
        g.text(this.font, s, x + 1, y + 1, 0x804A3A08, false);
        g.text(this.font, s, x, y, 0xFF000000 | r << 16 | gr << 8 | b, false);
        if (anim) {
            // un petit éclat doré qui scintille au coin du chiffre
            long phase = (t / 90 + Math.abs(s.hashCode() % 17)) % 14;
            if (phase < 5) {
                int sx = x + w, sy = y - 1;
                int c = phase == 2 ? GOLD_LIGHT : GOLD;
                g.fill(sx, sy - (phase == 2 ? 2 : 1), sx + 1, sy + (phase == 2 ? 3 : 2), c);
                g.fill(sx - (phase == 2 ? 2 : 1), sy, sx + (phase == 2 ? 3 : 2), sy + 1, c);
            }
        }
    }

    /** Volutes qui montent et s'effacent (vert et or). */
    protected void wisps(GuiGraphicsExtractor g, int x, int y, int w, int rise, int seed) {
        long t = System.currentTimeMillis();
        for (int k = 0; k < 5; k++) {
            long period = 1300 + (k * 211 + Math.abs(seed % 97)) % 500;
            double p = ((t + k * 377L + seed) % period) / (double) period;
            int base = (int) (Math.abs((seed * 31L + k * 53L) % Math.max(1, w)));
            int px = x + base + (int) Math.round(Math.sin(p * Math.PI * 2 + k) * 1.5);
            int py = y + 6 - (int) (p * rise);
            int alpha = (int) ((1 - p) * 0xB0);
            int color = (k % 2 == 0 ? 0xF2D470 : 0xC9A227) | alpha << 24;
            g.fill(px, py, px + 1, py + 1, color);
            if (p < 0.4) g.fill(px, py + 1, px + 1, py + 2, (color & 0x00FFFFFF) | (alpha / 2) << 24);
        }
    }

    /** Pourcentage coloré ; au-dessus du seuil choisi il devient brillant. right = aligné à droite. */
    protected void pct(GuiGraphicsExtractor g, double value, int x, int y, boolean right) {
        // pendant l'animation, le chiffre monte mais garde dès le début sa couleur finale
        double fin = value;
        value *= statEase;
        String s = HorseInfo.pctText(value);
        int px = right ? x - this.font.width(s) : x;
        if (isShiny(fin)) shiny(g, s, px, y);
        else text(g, s, px, y, fin >= 66 ? GREEN : fin >= 40 ? 0xFF8A6A0E : RED);
    }

    /** Stat fixe : toujours 100 % (c'est le maximum pour cette espèce), en bleu ardoise, avec sa barre pleine. */
    protected void fixedPct(GuiGraphicsExtractor g, int x, int y, boolean right) {
        fixedPct(g, 100, x, y, right);
    }

    /** Valeur fixe (la même pour toute l'espèce), en bleu ardoise. */
    protected void fixedPct(GuiGraphicsExtractor g, double value, int x, int y, boolean right) {
        String s = HorseInfo.pctText(value * statEase);
        text(g, s, right ? x - this.font.width(s) : x, y, FIXED);
    }

    protected void fixedBar(GuiGraphicsExtractor g, int x, int y, int w) {
        fixedBar(g, x, y, w, 100);
    }

    protected void fixedBar(GuiGraphicsExtractor g, int x, int y, int w, double value) {
        g.fill(x, y, x + w, y + 4, BTN_BORDER);
        g.fill(x + 1, y + 1, x + w - 1, y + 3, PAGE_DARK);
        int filled = (int) ((w - 2) * statEase * Math.max(0, Math.min(100, value)) / 100.0);
        g.fill(x + 1, y + 1, x + 1 + filled, y + 2, 0xFF7A9CC4);
        g.fill(x + 1, y + 2, x + 1 + filled, y + 3, FIXED);
    }

    /** Score d'une monture : en bleu (stat fixe) si toutes les stats comptées sont fixes pour son espèce. */
    protected void scorePct(GuiGraphicsExtractor g, HorseRecord r, int x, int y, boolean right) {
        if (HorseInfo.scoreFixed(r.species)) fixedPct(g, r.score(), x, y, right);   // vraie valeur, en bleu
        else pct(g, r.score(), x, y, right);
    }

    protected void scoreBar(GuiGraphicsExtractor g, HorseRecord r, int x, int y, int w) {
        if (HorseInfo.scoreFixed(r.species)) fixedBar(g, x, y, w, r.score());
        else bar(g, x, y, w, r.score());
    }

    /** Barre de score 0-100. */
    protected void bar(GuiGraphicsExtractor g, int x, int y, int w, double pct) {
        double fin = pct; // la couleur est celle de la valeur finale, même pendant que la barre se remplit
        pct *= statEase;
        g.fill(x, y, x + w, y + 4, BTN_BORDER);
        g.fill(x + 1, y + 1, x + w - 1, y + 3, PAGE_DARK);
        int filled = (int) ((w - 2) * Math.max(0, Math.min(100, pct)) / 100.0);
        if (isShiny(fin)) {
            g.fill(x + 1, y + 1, x + 1 + filled, y + 2, 0xFFF0CF5A);
            g.fill(x + 1, y + 2, x + 1 + filled, y + 3, 0xFFC99A1E);
            if (Settings.get().shinyAnimation && statEase >= 1f) { // le reflet attend que la barre soit pleine
                long t = System.currentTimeMillis();
                int glint = (int) ((t / 12) % (filled + 40)) - 20;
                for (int i = -2; i <= 2; i++) {
                    int gx = x + 1 + glint + i;
                    if (gx > x && gx < x + 1 + filled) g.fill(gx, y + 1, gx + 1, y + 3, i == 0 ? 0xFFFFFBE6 : 0xC0FFF0B0);
                }
            }
            return;
        }
        int color = fin >= 66 ? GREEN : fin >= 40 ? GOLD : RED;
        g.fill(x + 1, y + 1, x + 1 + filled, y + 3, color);
    }

    /** Ligne de stats courte, adaptée à l'espèce. */
    protected String statsLine(HorseRecord r) {
        StringBuilder sb = new StringBuilder();
        if (HorseInfo.useSpeed()) sb.append(HorseInfo.fmt1(r.speed)).append(" b/s");
        if (HorseInfo.hasJump(r.species) && HorseInfo.useJump()) sb.append(sb.isEmpty() ? "" : " · ").append(HorseInfo.fmt1(r.jump)).append(" bl");
        if (HorseInfo.useHealth()) sb.append(sb.isEmpty() ? "" : " · ").append(HorseInfo.fmt1(r.hearts)).append(" ♥");
        if (HorseInfo.isLlama(r.species) && r.strength > 0) sb.append(" · ").append(L.t("stat.strength_short", r.strength));
        return sb.toString();
    }

    // ---------- couvertures ----------

    /** Ruban de tissu (marque-page) qui pend sous la couverture. */
    protected Button ribbon(int x, int y, int w, int h, int colorIndex, Runnable action) {
        Deco d = add(x, y, w, h, () -> "", action, S_RIBBON);
        d.tab = colorIndex;
        return d.button;
    }

    /** Texte agrandi et centré. */
    protected void bigText(GuiGraphicsExtractor g, String s, int cx, int y, int color, float scale) {
        g.pose().pushMatrix();
        g.pose().translate(cx - this.font.width(s) * scale / 2f, y);
        g.pose().scale(scale);
        g.text(this.font, s, 0, 0, color, false);
        g.pose().popMatrix();
    }

    public static final int LEATHER = 0xFF2C4A24, LEATHER_DARK = 0xFF1E3418, GOLD_DARK = 0xFF8E6E12, GOLD_LIGHT = 0xFFF0D470;

    /** Couverture en cuir vert avec dorures (cadre double, coins ornés, nerfs du dos). */
    protected void leather(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean spineLeft) {
        g.fill(x + 4, y + 4, x + w + 4, y + h + 4, 0x66000000);
        g.fill(x, y, x + w, y + h, LEATHER_DARK);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, LEATHER);
        // grain du cuir
        for (int i = 0; i < w * h / 110; i++) { // grain du cuir (moins de points : plus léger à dessiner)
            int px = x + 2 + (int) ((i * 7919L) % (w - 4));
            int py = y + 2 + (int) ((i * 104729L / 7) % (h - 4));
            g.fill(px, py, px + 1, py + 1, (i % 3 == 0) ? 0x18FFFFFF : 0x22000000);
        }
        // dos du livre
        int sx = spineLeft ? x : x + w - 12;
        g.fill(sx, y, sx + 12, y + h, LEATHER_DARK);
        for (int k = 1; k <= 4; k++) {
            int by2 = y + k * h / 5;
            g.fill(sx + 1, by2 - 1, sx + 11, by2 + 1, GOLD_DARK);
        }
        // cadre doré double
        int fx = spineLeft ? x + 18 : x + 6, fw = w - 24;
        frame(g, fx, y + 6, fw, h - 12, GOLD);
        frame(g, fx + 3, y + 9, fw - 6, h - 18, GOLD_DARK);
        // coins ornés
        int[][] corners = {{fx, y + 6}, {fx + fw - 9, y + 6}, {fx, y + h - 15}, {fx + fw - 9, y + h - 15}};
        for (int[] c : corners) {
            g.fill(c[0] + 3, c[1], c[0] + 6, c[1] + 9, GOLD);
            g.fill(c[0], c[1] + 3, c[0] + 9, c[1] + 6, GOLD);
            g.fill(c[0] + 4, c[1] + 4, c[0] + 5, c[1] + 5, GOLD_LIGHT);
        }
    }

    protected void frame(GuiGraphicsExtractor g, int x, int y, int w, int h, int c) {
        g.fill(x, y, x + w, y + 1, c);
        g.fill(x, y + h - 1, x + w, y + h, c);
        g.fill(x, y, x + 1, y + h, c);
        g.fill(x + w - 1, y, x + w, y + h, c);
    }


    // ---------- animations : archiver, supprimer, restaurer ----------

    public static final int FX_ARCHIVE = 1, FX_DELETE = 2, FX_RESTORE = 3, FX_FAVORITE = 4, FX_UNFAVORITE = 5, FX_PET = 6, FX_CRUMBS = 7, FX_ZAP = 8, FX_SOUL = 9, FX_GOOD = 10, FX_QUESTION = 11, FX_BEST = 12;
    private static int fxColor = 0;
    /** Le tampon reste posé jusqu'à ce que la page se ferme. */
    private static boolean holdStamp = false;
    private static int fxType = 0;
    private static long fxStart = 0;
    private static int fxX, fxY, fxW, fxH;
    private static HorseRecord fxHorse;
    private static final long FX_MS = 1200, STAMP_DROP_MS = 120;
    /** Durée de l'animation en cours (le tampon « bon mélange » reste plus longtemps). */
    private static long fxDur = FX_MS;
    /** La page qui a lancé l'animation : si on change de page, l'animation (et le tampon) disparaît. */
    private static BookScreen fxOwner;

    /** Passe l'animation en cours à la page suivante (ex. « Restaurer » qui rouvre la fiche). */
    protected static void handOverEffect(BookScreen next) {
        if (fxType != 0) fxOwner = next;
    }

    /** Lance l'animation d'une fiche (rect = la zone de la fiche à l'écran), avec son bruit. */
    protected void startEffect(int type, HorseRecord r, int x, int y, int w, int h) {
        fxType = type;
        fxOwner = this;
        fxStart = System.currentTimeMillis();
        fxX = x; fxY = y; fxW = w; fxH = h;
        fxHorse = r;
        holdStamp = false;
        fxDur = type == FX_GOOD || type == FX_BEST ? 3500 : FX_MS;
        var sm = this.minecraft.getSoundManager();
        // Bruit sourd du tampon (un livre posé, joué grave), + un petit carillon pour « restaurer »
        sm.play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PUT, 0.6F, 1.0F));
        sm.play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PUT, 0.45F, 0.6F));
        if (type == FX_RESTORE || type == FX_GOOD || type == FX_BEST) sm.play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_CHIME, 1.3F, 0.7F));
    }

    private void drawEffect(GuiGraphicsExtractor g) {
        if (fxType == 0 || closedBook()) return;
        if (fxOwner != this) { // on a changé de page : plus d'animation ni de tampon
            fxType = 0;
            holdStamp = false;
            return;
        }
        long dt = System.currentTimeMillis() - fxStart;
        int cx = fxX + fxW / 2, cy = fxY + fxH / 2;
        if (dt > fxDur) {
            if (holdStamp && (fxType == FX_ARCHIVE || fxType == FX_DELETE)) {
                drawStamp(g, cx, cy, STAMP_DROP_MS + 1); // posé, sans s'effacer
                return;
            }
            fxType = 0;
            return;
        }
        if (fxType == FX_UNFAVORITE) {
            // petits nuages gris foncé qui montent en grossissant (villageois en colère)
            for (int k = 0; k < 5; k++) {
                long start = k * 110L;
                if (dt < start) continue;
                double p = (dt - start) / (double) (fxDur - 400);
                if (p >= 1) continue;
                int px = cx - 4 + (k % 2 == 0 ? -1 : 1) * (3 + k * 3) + (int) (Math.sin(p * 5 + k) * 2);
                int py = cy - 4 - (int) (p * (22 + k % 3 * 8));
                cloud(g, px, py, (int) ((1 - p) * 230), k % 2 == 0);
            }
            return;
        }
        if (fxType == FX_ZAP) {
            // étincelles jaunes et blanches en zigzag + un bref éclair blanc
            if (dt < 80) g.fill(cx - 14, cy - 14, cx + 14, cy + 14, 0x50FFFFE0);
            for (int k = 0; k < 16; k++) {
                double p = dt / (double) (fxDur - 400);
                if (p >= 1) continue;
                double ang = k * 2.39996;
                double dist = (8 + (k * 7919) % 14) * p * 1.6;
                int zig = ((int) (p * 12) + k) % 2 == 0 ? 1 : -1;
                int px = cx + (int) (Math.cos(ang) * dist) + zig;
                int py = cy + (int) (Math.sin(ang) * dist) + (int) (p * p * 10);
                int c = (int) ((1 - p) * 255) << 24 | (k % 3 == 0 ? 0xFFFFFF : k % 3 == 1 ? 0xFFE45A : 0xF8D030);
                g.fill(px, py, px + 1, py + 2, c);
                g.fill(px + zig, py + 2, px + zig + 1, py + 3, c);
            }
            return;
        }
        if (fxType == FX_QUESTION) {
            double p = dt / (double) fxDur;
            int a = (int) ((1 - p) * 230);
            if (a > 0) {
                g.pose().pushMatrix();
                g.pose().translate(cx - 4, cy - (float) (p * 16) - 6);
                g.pose().scale(1.5f);
                g.text(this.font, "?", 0, 0, a << 24 | 0x6B573F, false);
                g.pose().popMatrix();
            }
            return;
        }
        if (fxType == FX_SOUL) {
            double p = dt / (double) fxDur;
            int px = cx - 3 + (int) (Math.sin(p * 6) * 3), py = cy - (int) (p * 34);
            int a = (int) ((1 - p) * 200);
            int c1 = a << 24 | 0xF4F4F4, c2 = a << 24 | 0xD8D8DE;
            String[] px2 = {".##..", "####.", "#####", ".###."};
            for (int r = 0; r < px2.length; r++)
                for (int c = 0; c < 5; c++)
                    if (px2[r].charAt(c) == '#') g.fill(px + c * 2, py + r * 2, px + c * 2 + 2, py + r * 2 + 2, r == 0 ? c1 : c2);
            return;
        }
        if (fxType == FX_PET) {
            for (int k = 0; k < 5; k++) {
                long start = k * 80L;
                if (dt < start) continue;
                double p = (dt - start) / (double) (fxDur - 400);
                if (p >= 1) continue;
                int hx = cx - 3 + (int) (Math.sin(p * 6 + k * 1.7) * (4 + k * 2));
                int hy = cy - (int) (p * (24 + k % 3 * 8));
                heart(g, hx, hy, (int) ((1 - p) * 255) << 24 | (k % 2 == 0 ? 0xE0607A : 0xC2407A));
            }
            return;
        }
        if (fxType == FX_CRUMBS) {
            // miettes qui sautent puis retombent
            for (int k = 0; k < 14; k++) {
                double p = dt / (double) (fxDur - 300);
                if (p >= 1) continue;
                double vx = ((k * 37) % 21 - 10) / 10.0;
                double vy = -1.2 - ((k * 53) % 10) / 10.0;
                int px = cx + (int) (vx * p * 18);
                int py = cy + (int) ((vy * p + 2.2 * p * p) * 18);
                int shade = k % 3 == 0 ? 0x222222 : 0;
                int col = Math.max(0, (fxColor & 0xFF0000) - (shade << 16 & 0xFF0000)) | Math.max(0, (fxColor & 0xFF00) - (shade & 0xFF00)) | Math.max(0, (fxColor & 0xFF) - (shade & 0xFF));
                int size = k % 4 == 0 ? 2 : 1;
                g.fill(px, py, px + size, py + size, (int) ((1 - p) * 255) << 24 | col);
            }
            return;
        }
        if (fxType == FX_FAVORITE) {
            // une gerbe de petits coeurs qui montent en se balançant
            for (int k = 0; k < 12; k++) {
                long start = k * 45L;
                if (dt < start) continue;
                double p = (dt - start) / (double) (fxDur - 300);
                if (p >= 1) continue;
                int hx = cx - 3 + (int) (Math.sin(p * 7 + k * 1.3) * (6 + k % 4 * 4)) + (k % 2 == 0 ? -k : k);
                int hy = cy - (int) (p * (40 + k % 3 * 12));
                heart(g, hx, hy, (int) ((1 - p) * 255) << 24 | (k % 3 == 0 ? 0xE0607A : 0xC2407A));
            }
            return;
        }
        drawStamp(g, cx, cy, dt);
        if (dt < STAMP_DROP_MS) return; // les particules partent à l'impact du tampon
        double t = (dt - STAMP_DROP_MS) / (double) (Math.min(fxDur, FX_MS) - STAMP_DROP_MS);
        if (t >= 1) return; // les particules s'arrêtent ; le tampon, lui, peut rester plus longtemps
        int n = fxType == FX_RESTORE ? 26 : 34;
        for (int k = 0; k < n; k++) {
            // direction et vitesse « au hasard » mais stables pour chaque particule
            double ang = (k * 2.39996) % (Math.PI * 2);
            double speed = 0.35 + ((k * 7919) % 100) / 160.0;
            double dist = speed * t * Math.max(fxW, fxH) * 0.6;
            int px, py, color;
            int alpha = (int) ((1 - t) * 255);
            switch (fxType) {
                case FX_ARCHIVE -> { // poussière de papier qui retombe
                    px = cx + (int) (Math.cos(ang) * dist);
                    py = cy + (int) (Math.sin(ang) * dist * 0.6 + t * t * 30);
                    color = (k % 3 == 0 ? 0xD6C394 : k % 3 == 1 ? 0xB89A62 : 0x8A7350);
                }
                case FX_DELETE -> { // cendres sombres qui tombent
                    px = cx + (int) (Math.cos(ang) * dist * 0.8);
                    py = cy + (int) (Math.sin(ang) * dist * 0.4 + t * t * 45);
                    color = (k % 2 == 0 ? 0x5A4632 : 0x8E1E19);
                }
                default -> { // étincelles dorées qui montent
                    px = cx + (int) (Math.cos(ang) * dist);
                    py = cy + (int) (Math.sin(ang) * dist * 0.5 - t * 35);
                    color = (k % 2 == 0 ? 0xF0D470 : 0xC9A227);
                }
            }
            int c = alpha << 24 | color;
            if (fxType == FX_RESTORE && k % 3 == 0) {
                g.fill(px, py - 1, px + 1, py + 2, c);
                g.fill(px - 1, py, px + 2, py + 1, c);
            } else {
                int size = k % 4 == 0 ? 2 : 1;
                g.fill(px, py, px + size, py + size, c);
            }
        }
    }

    /** Tampon encreur qui s'écrase en tournant légèrement, reste un instant puis s'efface. */
    private void drawStamp(GuiGraphicsExtractor g, int cx, int cy, long dt) {
        String word = L.t(fxType == FX_ARCHIVE ? "stamp.archive" : fxType == FX_DELETE ? "stamp.delete" : fxType == FX_GOOD ? "stamp.good" : fxType == FX_BEST ? "stamp.best_pair" : "stamp.restore");
        int ink = fxType == FX_ARCHIVE ? 0x2E5FA8 : fxType == FX_DELETE ? 0xA8321E : fxType == FX_GOOD || fxType == FX_BEST ? 0x2F7A3A : 0x3E7A2A;
        float scale;
        int alpha;
        if (dt < STAMP_DROP_MS) {                     // il descend
            float p = dt / (float) STAMP_DROP_MS;
            scale = 2.6f - 1.0f * p;
            alpha = (int) (120 + 135 * p);
        } else if (dt < fxDur - 350 || holdStamp) {   // il est posé
            scale = 1.6f;
            alpha = 255;
        } else {                                      // l'encre s'efface
            float p = (dt - (fxDur - 350)) / 350f;
            scale = 1.6f;
            alpha = (int) (235 * (1 - p));
        }
        if (alpha <= 0) return;
        int c = alpha << 24 | ink;
        int tw = this.font.width(word);
        g.pose().pushMatrix();
        g.pose().translate(cx, cy);
        g.pose().rotate(-0.21f);
        g.pose().scale(scale);
        // cadre double du tampon (sans fond, comme un vrai tampon encreur)
        int hw = tw / 2 + 5, hh = 8;
        frame(g, -hw, -hh, hw * 2, hh * 2, c);
        frame(g, -hw + 2, -hh + 2, hw * 2 - 4, hh * 2 - 4, c);
        // texte en gras (2 passages décalés d'un pixel) pour qu'il reste lisible sur la page
        g.text(this.font, word, -tw / 2, -4, c, false);
        g.text(this.font, word, -tw / 2 + 1, -4, c, false);
        // petites irrégularités d'encre (le tampon n'est jamais parfait)
        for (int k = 0; k < 6; k++) {
            int px = -hw + 3 + (k * 37) % (hw * 2 - 6), py = -hh + 3 + (k * 11) % (hh * 2 - 6);
            g.fill(px, py, px + 1, py + 1, (alpha / 3) << 24 | 0xF2E6C4);
        }
        g.pose().popMatrix();
        // à l'impact : un léger choc autour
        if (dt >= STAMP_DROP_MS && dt < STAMP_DROP_MS + 90) {
            int r = (int) (hw * 1.6 + (dt - STAMP_DROP_MS) / 6);
            int sc = 0x40 << 24 | ink;
            g.fill(cx - r, cy - 1, cx - r + 4, cy, sc);
            g.fill(cx + r - 4, cy - 1, cx + r, cy, sc);
            g.fill(cx - 1, cy - r / 2, cx, cy - r / 2 + 3, sc);
            g.fill(cx - 1, cy + r / 2 - 3, cx, cy + r / 2, sc);
        }
    }

    @Override
    public void onClose() {
        if (closeAt > 0) {
            closeAt = 0;
            holdStamp = false;
            fxType = 0;
        }
        Notebook.saveIfDirty();
        this.minecraft.gui.setScreen(parent);
    }
}
