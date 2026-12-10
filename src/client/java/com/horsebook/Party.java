package com.horsebook;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * La fête (musique + confettis), utilisée par la Collection et par un petit secret de la 4e de couverture.
 * level : 1 = 35 robes, 2 = tout en double, 3 = tout brillant (dragon + morceau techno-cheval).
 */
public class Party {

    /** La fête en cours (une seule à la fois), qui continue même si on tourne les pages ou ferme le livre. */
    public static Party current;
    /** La page où le tampon de la fête s'affiche (null = pas de tampon). */
    public BookScreen.Section stampSection;

    public static Party begin(int level, BookScreen.Section stampOn) {
        Party p = new Party();
        p.stampSection = stampOn;
        p.start(level);
        current = p;
        return p;
    }

    /** Le secret de la 4e de couverture : la musique sans le dragon, avec des cookies et des têtes. */
    public static void beginSecret() {
        Party p = new Party();
        p.cookies = true;
        p.secret = true;
        p.start(3);
        current = p;
    }

    /** Appelé à chaque tick du jeu : la musique continue même livre fermé. */
    public static void tickGlobal() {
        if (current == null) return;
        if (net.minecraft.client.Minecraft.getInstance().level == null) { current = null; return; } // on a quitté le monde
        current.pump();
        if (!current.running()) current = null;
    }

    /** Confettis par-dessus le jeu quand le livre est fermé (appelé par l'affichage à l'écran). */
    public static void drawHud(GuiGraphicsExtractor g, net.minecraft.client.DeltaTracker delta) {
        Party p = current;
        if (p == null) return;
        if (net.minecraft.client.Minecraft.getInstance().gui.screen() instanceof BookScreen) return; // le livre s'en occupe
        p.pump();
        if (p.running()) p.drawConfetti(g, p.elapsed(), g.guiWidth(), g.guiHeight());
    }

    public int partyLevel = 0;
    public long partyStart = 0;
    public long partyLength = 0;
    private final List<long[]> partySounds = new java.util.ArrayList<>(); // {temps, son, hauteur, volume}
    private int partyNext = 0;
    /** Des cookies tombent avec les confettis. */
    public boolean cookies = false;
    /** Fête secrète (4e de couverture) : pas de dragon ni de tampon, la musique démarre tout de suite. */
    public boolean secret = false;
    /** Dernière musique du secret (true = « Hi-Han Électro ») ; null = pas encore jouée depuis le lancement du jeu. */
    private static Boolean lastSecretDonkey = null;

    /** La tête du skin de Mr_Cookie_112 (8 × 8 pixels). */
    private static final int[][] HEAD = {
            {0xFF141415, 0xFF1A1A1B, 0xFF202021, 0xFF262627, 0xFF202021, 0xFF1A1A1B, 0xFF141415, 0xFF0E0E0F},
            {0xFF1A1A1B, 0xFF202021, 0xFF262627, 0xFF2C2C2D, 0xFF262627, 0xFF202021, 0xFF1A1A1B, 0xFF141415},
            {0xFF512323, 0xFF572626, 0xFF5D2929, 0xFF572626, 0xFF512323, 0xFF4B2020, 0xFF451D1D, 0xFF3F1A1A},
            {0xFF262627, 0xFF2C2C2D, 0xFF323233, 0xFF383839, 0xFF323233, 0xFF2C2C2D, 0xFF262627, 0xFF202021},
            {0xFFCBB568, 0xFFA9D0E7, 0xFFB3DCF3, 0xFFCBB568, 0xFFF4D2BF, 0xFFEECCB9, 0xFF705839, 0xFFE7C1AC},
            {0xFFD1BB6B, 0xFF9FC4DB, 0xFFA9D0E7, 0xFFD1BB6B, 0xFFFAD7C4, 0xFFF4D2BF, 0xFF58442D, 0xFFECC7B3},
            {0xFFEECCB9, 0xFFD7C16E, 0xFFDDC771, 0xFF3A281E, 0xFF34241B, 0xFF2E2018, 0xFFF4D2BF, 0xFFEECCB9},
            {0xFFCBB568, 0xFF221812, 0xFF281C15, 0xFFD6B8A6, 0xFFD6B8A6, 0xFF281C15, 0xFF221812, 0xFF281C15}};

    /** Petite tête de Mr_Cookie_112 (scale = taille d'un pixel). */
    public static void head(GuiGraphicsExtractor g, int x, int y, int scale) {
        Pixels pix = new Pixels(g, scale);
        for (int r = 0; r < 8; r++)
            for (int c = 0; c < 8; c++) pix.px(x + c * scale, y + r * scale, HEAD[r][c]);
        pix.flush();
    }

    /** Vrai tant que la fête (et ses derniers confettis) n'est pas finie. */
    public boolean running() {
        if (partyLevel != 0 && System.currentTimeMillis() - partyStart > partyLength + 3500) partyLevel = 0;
        return partyLevel != 0;
    }

    public long elapsed() {
        return System.currentTimeMillis() - partyStart;
    }

    // Sons de la fête : chacun est cherché par son nom dans Minecraft (marche que ce soit un son simple ou un « Holder »)
    private static final String[] SOUND_NAMES = {
            "UI_TOAST_CHALLENGE_COMPLETE", "BOOK_PUT", "ENDER_DRAGON_DEATH",           // 0-2
            "HORSE_GALLOP", "HORSE_BREATHE", "HORSE_AMBIENT", "HORSE_JUMP",              // 3-6
            "HORSE_STEP", "HORSE_LAND", "HORSE_EAT",                                     // 7-9
            "NOTE_BLOCK_BASEDRUM", "NOTE_BLOCK_SNARE", "NOTE_BLOCK_HAT",                 // 10-12
            "NOTE_BLOCK_BASS", "NOTE_BLOCK_BIT", "NOTE_BLOCK_PLING", "NOTE_BLOCK_CHIME", // 13-16
            "VILLAGER_AMBIENT", "VILLAGER_YES", "VILLAGER_NO", "VILLAGER_CELEBRATE",     // 17-20
            "PLAYER_LEVELUP", "NOTE_BLOCK_COW_BELL", "HORSE_ANGRY",                      // 21-23
            // pour le morceau des autres montures (si un son n'existe pas, on essaie le suivant après « | »)
            "DONKEY_AMBIENT", "DONKEY_ANGRY", "DONKEY_EAT|DONKEY_AMBIENT",              // 24-26
            "LLAMA_SPIT|LLAMA_AMBIENT", "LLAMA_AMBIENT", "LLAMA_ANGRY|LLAMA_AMBIENT",    // 27-29
            "GOAT_SCREAMING_AMBIENT|GOAT_AMBIENT|DONKEY_ANGRY", "CAMEL_AMBIENT|DONKEY_AMBIENT", // 30-31
            "MULE_AMBIENT|DONKEY_AMBIENT", "COW_AMBIENT|DONKEY_AMBIENT", "PIG_AMBIENT|DONKEY_AMBIENT", // 32-34
            "CHICKEN_AMBIENT|DONKEY_AMBIENT", "SHEEP_AMBIENT|LLAMA_AMBIENT",            // 35-36
            "SKELETON_HORSE_AMBIENT|HORSE_AMBIENT", "ZOMBIE_HORSE_AMBIENT|HORSE_AMBIENT", // 37-38
            "NOTE_BLOCK_DIDGERIDOO|NOTE_BLOCK_BASS", "NOTE_BLOCK_BANJO|NOTE_BLOCK_PLING", // 39-40
            "NOTE_BLOCK_XYLOPHONE|NOTE_BLOCK_CHIME", "CAMEL_DASH|DONKEY_ANGRY"};        // 41-42
    private static final int SND_CHALLENGE = 0, SND_STAMP = 1, SND_DRAGON = 2, SND_GALLOP = 3, SND_BREATHE = 4, SND_NEIGH = 5,
            SND_JUMP = 6, SND_STEP = 7, SND_LAND = 8, SND_EAT = 9, KICK = 10, SNARE = 11, HAT = 12, BASS = 13, BIT = 14,
            PLING = 15, CHIME = 16, VIL_HM = 17, VIL_YES = 18, VIL_NO = 19, VIL_PARTY = 20, LEVELUP = 21, COWBELL = 22,
            WHINNY = 23, HEEHAW = 24, DONKEY_MAD = 25, DONKEY_EAT = 26, SPIT = 27, LLAMA = 28, LLAMA_MAD = 29,
            GOAT = 30, CAMEL = 31, MULE = 32, COW = 33, PIG = 34, CHICKEN = 35, SHEEP = 36, SKELLY = 37, ZOMBIE = 38,
            DIDGE = 39, BANJO = 40, XYLO = 41, DASH = 42;
    private static final net.minecraft.sounds.SoundEvent[] SOUND_CACHE = new net.minecraft.sounds.SoundEvent[SOUND_NAMES.length];

    private static net.minecraft.sounds.SoundEvent sound(int i) {
        if (SOUND_CACHE[i] != null) return SOUND_CACHE[i];
        for (String name : SOUND_NAMES[i].split("\\|")) {
            try {
                Object o = net.minecraft.sounds.SoundEvents.class.getField(name).get(null);
                if (o instanceof net.minecraft.core.Holder<?> h) o = h.value();
                SOUND_CACHE[i] = (net.minecraft.sounds.SoundEvent) o;
                return SOUND_CACHE[i];
            } catch (Throwable ignored) {
                // pas trouvé : on essaie le nom suivant
            }
        }
        SOUND_CACHE[i] = net.minecraft.sounds.SoundEvents.HORSE_AMBIENT; // son introuvable : un hennissement
        return SOUND_CACHE[i];
    }

    /** Ajoute un son : moment, son, hauteur (0.5 à 2), volume. */
    private void note(long t, int snd, float pitch, float vol) {
        partySounds.add(new long[]{t, snd, Math.round(Math.max(0.5f, Math.min(2.0f, pitch)) * 100), Math.round(vol * 100)});
    }

    private void note(long t, int snd, float pitch) {
        note(t, snd, pitch, 0.8f);
    }

    /** Hauteur d'une note de bloc musical (0 = fa#, 12 = fa# au-dessus, 24 = 2 octaves). */
    private static float nb(int semi) {
        return (float) Math.pow(2, (semi - 12) / 12.0);
    }

    // Les accords du morceau (la mineur) : la m – fa – do – sol
    private static final int[] BASS_ROOT = {3, 11, 6, 1};
    private static final int[][] ARP = {{15, 18, 22, 18}, {11, 15, 18, 15}, {13, 18, 22, 18}, {13, 17, 20, 17}};
    private static final int[][] MELODY = {
            {22, 20, 18, 20, 22, 22, 22, -1}, {20, 20, 20, -1, 22, 18, 18, -1},
            {22, 20, 18, 20, 22, 22, 22, 22}, {20, 20, 22, 20, 18, -1, -1, -1}};

    /**
     * Le morceau de la grosse fête (128 BPM, en la mineur) : blocs musicaux (grosse caisse, caisse claire,
     * charleston, basse, « bit » 8-bit, pling), bruits de cheval et villageois façon YouTube Poop.
     * intro → montée → drop → coupure (villageois et chevaux qui bégaient) → 2e drop avec la mélodie → final.
     */
    private long horseTechno(long t0) {
        long s16 = 117, bar = s16 * 16;
        long t = t0;
        // 1) intro (2 mesures) : arpège 8-bit tout doux + galop
        for (int b = 0; b < 2; b++) {
            for (int i = 0; i < 16; i++) {
                note(t + i * s16, BIT, nb(ARP[b][i % 4]), 0.35f);
                if (i % 2 == 0) note(t + i * s16, SND_GALLOP, 1.0f, 0.8f);   // un vrai galop : on reconnaît le cheval tout de suite
            }
            if (b == 0) note(t, SND_NEIGH, 1.0f, 1.0f);                       // hennissement bien clair au début
            t += bar;
        }
        // 2) montée (2 mesures) : caisse claire de plus en plus serrée, pling qui grimpe, « hmm ? » du villageois
        for (int i = 0; i < 16; i++) note(t + i * s16 * 2, SNARE, 1.0f, 0.4f + i * 0.02f);
        for (int i = 0; i < 16; i++) note(t + bar + i * s16, SNARE, 1.0f + i * 0.03f, 0.6f);
        for (int i = 0; i < 8; i++) note(t + i * s16 * 4, PLING, nb(6 + i * 2), 0.5f);
        note(t + bar, VIL_HM, 1.0f, 0.9f);
        note(t + bar * 2 - s16 * 2, SND_BREATHE, 1.8f, 0.9f);
        note(t + bar * 2 - s16 * 4, WHINNY, 1.0f, 1.0f);                    // le cheval se cabre juste avant le drop
        t += bar * 2;
        // 3) 1er drop (4 mesures)
        t = drop(t, false);
        // 4) coupure façon YTP (2 mesures) : le villageois et le cheval qui bégaient
        note(t, WHINNY, 1.0f, 1.0f);
        for (int i = 1; i < 8; i++) note(t + i * s16 * 2, i % 2 == 0 ? VIL_HM : SND_NEIGH, 0.6f + i * 0.17f, 0.8f);
        note(t + bar, VIL_NO, 1.0f, 1.0f);
        note(t + bar + s16 * 3, VIL_NO, 1.3f, 1.0f);
        note(t + bar + s16 * 6, VIL_YES, 1.6f, 1.0f);
        for (int i = 8; i < 16; i++) note(t + bar + i * s16, KICK, 0.6f + i * 0.05f, 0.9f);
        note(t + bar * 2 - s16, SND_JUMP, 1.4f, 0.9f);
        t += bar * 2;
        // 5) 2e drop avec la mélodie (4 mesures)
        t = drop(t, true);
        // 6) final : accord, grand hennissement, le villageois fait la fête, montée de niveau
        note(t, KICK, 0.6f, 1.0f);
        note(t, BASS, nb(BASS_ROOT[0]), 1.0f);
        for (int k : new int[]{15, 18, 22}) {
            note(t, BIT, nb(k), 0.6f);
            note(t, PLING, nb(k), 0.6f);
        }
        note(t + s16 * 2, SND_NEIGH, 1.0f, 1.0f);
        note(t + s16 * 3, WHINNY, 1.0f, 0.9f);
        for (int i = 0; i < 4; i++) note(t + s16 * 5 + i * s16, SND_GALLOP, 1.0f, 0.7f); // il repart au galop
        note(t + s16 * 4, VIL_PARTY, 1.0f, 1.0f);
        note(t + s16 * 6, LEVELUP, 1.0f, 0.7f);
        return t + s16 * 6 + 2000;
    }

    /** 4 mesures de « drop » (la m – fa – do – sol). */
    private long drop(long t, boolean withMelody) {
        long s16 = 117;
        for (int b = 0; b < 4; b++) {
            for (int i = 0; i < 16; i++) {
                long at = t + i * s16;
                if (i % 4 == 0) note(at, KICK, 0.6f, 1.0f);                               // grosse caisse
                if (i == 0) note(at, SND_LAND, 0.5f, 0.6f);                               // + un sabot qui retombe
                if (i == 4 || i == 12) note(at, SNARE, 1.0f, 0.8f);                       // caisse claire
                if (i == 12 && b % 2 == 1) note(at, SND_BREATHE, 1.4f, 0.5f);             // + le souffle du cheval
                if (i % 4 == 2) note(at, HAT, 1.6f, 0.5f);                                // charleston
                if (i % 4 == 2 || i % 4 == 3) note(at, SND_GALLOP, 1.0f, 0.6f);         // « ta-dam » du galop
                if (withMelody && i % 2 == 1) note(at, HAT, 1.9f, 0.3f);
                if (i % 2 == 0) note(at, BASS, nb(BASS_ROOT[b] + (i % 8 == 6 ? 12 : 0)), 0.9f); // basse
                note(at, BIT, nb(ARP[b][i % 4]), 0.25f);                                  // arpège 8-bit
                if (withMelody && i % 2 == 0) {
                    int n = MELODY[b][i / 2];
                    if (n >= 0) note(at, PLING, nb(n), 0.7f);                             // la mélodie
                }
                if (i == 14 && b == 1) note(at, COWBELL, 1.2f, 0.6f);
            }
            if (b == 0 || b == 2) note(t, SND_NEIGH, 1.0f, 0.9f);                        // hennissement bien reconnaissable
            if (b == 1) note(t + s16 * 8, SND_NEIGH, nb(BASS_ROOT[b] + 12), 0.5f);         // + un cri accordé sur la musique
            if (b == 3) note(t + s16 * 4, SND_EAT, 1.0f, 0.7f);                           // il croque une pomme
            if (b == 3) note(t + s16 * 10, VIL_HM, 1.5f, 0.8f);                           // « hmm ! » en fin de phrase
            t += s16 * 16;
        }
        return t;
    }

    // ================= Le morceau des autres montures : « Hi-Han Électro » =================
    // Plus rapide (150 BPM), en ré mineur : ré m – si bémol – fa – do.
    // Surtout des ânes (hi-han), des lamas qui crachent, une chèvre qui hurle, des chameaux et toute la ferme.
    private static final long D16 = 100;                       // une double-croche à 150 BPM
    private static final int[] D_ROOT = {8, 4, 11, 6};        // ré, si bémol, fa, do (basse)
    private static final int[][] D_ARP = {{15, 20, 23, 20}, {16, 20, 23, 20}, {15, 18, 23, 18}, {13, 18, 22, 18}};
    private static final int[][] D_MEL = {
            {20, -1, 20, 23, 22, 20, 18, -1}, {20, -1, 20, 23, 24, 23, 20, -1},
            {23, 22, 20, 18, 20, -1, 15, -1}, {18, 20, 22, -1, 20, -1, -1, -1}};

    private long donkeyTechno(long t0) {
        long bar = D16 * 16;
        long t = t0;
        // 1) intro (2 mesures) : gros « hi-han », banjo 8-bit, cloche de vache à contretemps, la poule qui répond
        note(t, HEEHAW, 1.0f, 1.0f);
        for (int b = 0; b < 2; b++) {
            for (int i = 0; i < 16; i++) {
                long at = t + i * D16;
                note(at, BANJO, nb(D_ARP[b][i % 4]), 0.35f);
                if (i % 4 == 2) note(at, COWBELL, 1.0f, 0.45f);
                if (b == 1 && i % 4 == 0) note(at, KICK, 0.6f, 0.6f);
            }
            if (b == 1) note(t + D16 * 6, CHICKEN, 1.2f, 0.8f);
            if (b == 1) note(t + D16 * 12, HEEHAW, 1.3f, 0.8f);
            t += bar;
        }
        // 2) montée (2 mesures) : caisse claire qui s'accélère, xylophone qui grimpe, crachats de lama, la chèvre crie
        for (int i = 0; i < 8; i++) note(t + i * D16 * 2, SNARE, 1.0f, 0.4f + i * 0.04f);
        for (int i = 0; i < 16; i++) note(t + bar + i * D16, SNARE, 1.0f + i * 0.04f, 0.65f);
        for (int i = 0; i < 8; i++) note(t + i * D16 * 4, XYLO, nb(8 + i * 2), 0.55f);
        note(t + D16 * 8, SPIT, 1.0f, 0.9f);
        note(t + bar, MULE, 1.0f, 0.9f);
        note(t + bar + D16 * 8, SPIT, 1.3f, 0.9f);
        note(t + bar * 2 - D16 * 4, GOAT, 1.0f, 1.0f);                       // AAAAAH ! juste avant le drop
        t += bar * 2;
        // 3) 1er drop (4 mesures)
        t = donkeyDrop(t, false);
        // 4) coupure façon YouTube Poop (2 mesures) : la chorale de la ferme qui bégaie, accordée sur ré mineur
        int[] choir = {HEEHAW, COW, PIG, SHEEP, HEEHAW, LLAMA, CHICKEN, HEEHAW};
        int[] notes = {8, 11, 15, 20, 15, 11, 13, 20};
        for (int i = 0; i < 8; i++) note(t + i * D16 * 2, choir[i], nb(notes[i]), 0.9f);
        note(t + bar, DONKEY_MAD, 1.0f, 1.0f);
        for (int i = 0; i < 6; i++) note(t + bar + D16 * 2 + i * D16, HEEHAW, 0.7f + i * 0.2f, 0.8f); // hi-hi-hi-han !
        note(t + bar + D16 * 9, SKELLY, 1.0f, 0.8f);
        note(t + bar + D16 * 11, ZOMBIE, 1.0f, 0.8f);
        for (int i = 12; i < 16; i++) note(t + bar + i * D16, KICK, 0.6f + i * 0.05f, 0.9f);
        note(t + bar * 2 - D16 * 2, DASH, 1.0f, 0.9f);                       // le chameau fonce
        t += bar * 2;
        // 5) 2e drop avec la mélodie (4 mesures)
        t = donkeyDrop(t, true);
        // 6) final : accord, toute la ferme crie en même temps, montée de niveau
        note(t, KICK, 0.6f, 1.0f);
        note(t, DIDGE, nb(D_ROOT[0]), 1.0f);
        for (int k : new int[]{15, 20, 23}) {
            note(t, BANJO, nb(k), 0.6f);
            note(t, PLING, nb(k), 0.5f);
        }
        note(t + D16 * 2, HEEHAW, 1.0f, 1.0f);
        note(t + D16 * 3, LLAMA, 1.0f, 0.8f);
        note(t + D16 * 3, CAMEL, 1.0f, 0.8f);
        note(t + D16 * 4, GOAT, 1.2f, 0.7f);
        note(t + D16 * 5, VIL_PARTY, 1.0f, 0.9f);
        note(t + D16 * 7, DONKEY_MAD, 1.2f, 0.9f);
        note(t + D16 * 8, LEVELUP, 1.0f, 0.7f);
        return t + D16 * 8 + 2000;
    }

    /** 4 mesures de « drop » électro : basse à contretemps (didgeridoo), grosse caisse à chaque temps, des ânes partout. */
    private long donkeyDrop(long t, boolean withMelody) {
        for (int b = 0; b < 4; b++) {
            for (int i = 0; i < 16; i++) {
                long at = t + i * D16;
                if (i % 4 == 0) note(at, KICK, 0.6f, 1.0f);                                 // boum
                if (i % 4 == 2) note(at, DIDGE, nb(D_ROOT[b]), 0.9f);                        // basse électro « wob »
                if (i % 4 == 3) note(at, BASS, nb(D_ROOT[b] + 12), 0.6f);
                if (i == 4 || i == 12) note(at, SNARE, 1.0f, 0.7f);                          // caisse claire…
                if (i == 4 || i == 12) note(at, SPIT, 1.4f, 0.35f);                          // … + un crachat de lama
                note(at, HAT, i % 2 == 0 ? 1.8f : 2.0f, i % 2 == 0 ? 0.45f : 0.25f);         // charleston serré
                if (i % 2 == 1) note(at, BANJO, nb(D_ARP[b][(i / 2) % 4]), 0.25f);           // arpège banjo
                if (withMelody && i % 2 == 0) {
                    int n = D_MEL[b][i / 2];
                    if (n >= 0) note(at, XYLO, nb(n), 0.7f);                                 // la mélodie au xylophone
                }
            }
            // un « hi-han » accordé sur l'accord à chaque mesure, et d'autres animaux pour répondre
            note(t, HEEHAW, nb(D_ROOT[b] + 12), 0.9f);
            if (b == 1) note(t + D16 * 10, LLAMA, 1.2f, 0.7f);
            if (b == 2) note(t + D16 * 8, CAMEL, 1.0f, 0.8f);
            if (b == 3) {
                note(t + D16 * 6, DONKEY_EAT, 1.0f, 0.7f);
                note(t + D16 * 12, withMelody ? GOAT : DONKEY_MAD, 1.0f, 0.8f);
            }
            if (withMelody && b == 0) note(t + D16 * 8, MULE, 1.4f, 0.7f);
            if (withMelody && b == 2) note(t + D16 * 14, COW, 1.5f, 0.7f);
            t += D16 * 16;
        }
        return t;
    }

    /**
     * Lance la fête : 1 = 35 robes, 2 = tout en double, 3 = tout brillant (le dragon + musique de cheval),
     * 4 = 1 de chaque autre monture, 5 = 2 de chaque, 6 = toutes brillantes (le dragon + musique des ânes).
     */
    public void start(int level) {
        partyLevel = level;
        partyStart = System.currentTimeMillis();
        partySounds.clear();
        partyNext = 0;
        if (level == 1 || level == 2 || level == 4 || level == 5) {
            note(0, SND_CHALLENGE, 1.0f, 1.0f);
            note(350, SND_STAMP, 0.5f, 1.0f);
            if (level == 4) note(900, HEEHAW, 1.0f, 0.9f);  // un petit « hi-han » de joie
            if (level == 5) {                               // deux « hi-han » : un pour chaque exemplaire
                note(900, HEEHAW, 1.0f, 0.9f);
                note(1500, HEEHAW, 1.3f, 0.9f);
            }
            partyLength = level == 2 || level == 5 ? 8000 : 7000;
        } else if (level == 6) {
            note(0, SND_DRAGON, 1.0f, 0.5f);
            note(350, SND_STAMP, 0.5f, 1.0f);
            long end = donkeyTechno(10500);
            partyLength = end + 2500;
        } else {
            // le dragon en entier (~10 s), puis le morceau « techno-cheval » (le secret saute le dragon)
            if (!secret) {
                note(0, SND_DRAGON, 1.0f, 0.5f);
                note(350, SND_STAMP, 0.5f, 1.0f);
            }
            // le secret tire au sort une des 2 musiques (cheval ou âne) ; sinon c'est celle des chevaux
            long end;
            if (secret) {
                // le secret alterne les 2 musiques (cheval, âne, cheval…) ; la toute première est tirée au sort
                lastSecretDonkey = lastSecretDonkey == null ? Math.random() < 0.5 : !lastSecretDonkey;
                end = lastSecretDonkey ? donkeyTechno(300) : horseTechno(300);
            } else {
                end = horseTechno(10500);
            }
            partyLength = end + 2500;
        }
        partySounds.sort(java.util.Comparator.comparingLong(e -> e[0])); // dans l'ordre du temps
    }

    /** Joue les sons de la fête dont l'heure est venue (appelé à chaque image : le rythme reste précis). */
    public void pump() {
        if (partyLevel == 0) return;
        long dt = System.currentTimeMillis() - partyStart;
        while (partyNext < partySounds.size() && partySounds.get(partyNext)[0] <= dt) {
            long[] e = partySounds.get(partyNext++);
            float pitch = e[2] / 100f, vol = e[3] / 100f;
            var sound = sound((int) e[1]);
            net.minecraft.client.Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(sound, pitch, vol));
        }
    }

    /** Petit mélangeur : un nombre « au hasard » mais toujours le même pour une même graine. */
    private static int mix(long x) {
        x ^= x >>> 33;
        x *= 0xff51afd7ed558ccdL;
        x ^= x >>> 33;
        x *= 0xc4ceb9fe1a85ec53L;
        x ^= x >>> 33;
        return (int) (x & 0x7fffffff);
    }

    /** Confettis et rubans de toutes les couleurs, sur tout l'écran, tant que la fête dure. */
    public void drawConfetti(GuiGraphicsExtractor g, long dt, int width, int height) {
        int[] cols = {0xF0D470, 0xC9A227, 0xE0607A, 0xC2407A, 0x3E7A2A, 0x6AAA44, 0x2E5FA8, 0x4FA8E0,
                0xA070FF, 0x7A3E8E, 0xF08030, 0xE04040, 0xFFFFFF, 0x40D0C0};
        int n = cookies ? 120 : partyLevel == 3 || partyLevel == 6 ? 170 : 130; // le secret dessine des têtes et des cookies : un peu moins d'éléments
        for (int k = 0; k < n; k++) {
            int h0 = mix(k * 31L + 7);
            long fall = 2600 + h0 % 2200;                  // chacun tombe à sa vitesse
            long offset = mix(k * 131L + 3) % fall;        // et part à son moment
            long local = dt - offset;
            if (local < 0) continue;
            long cycle = local / fall;
            if (offset + cycle * fall > partyLength) continue; // plus de nouveaux après la fête
            double t = (local % fall) / (double) fall;
            int h = mix(k * 7919L + cycle * 104729L + 11); // nouvelle position/couleur à chaque passage
            int color = 0xFF000000 | cols[h % cols.length];
            double sway = 4 + (h >> 8) % 9;
            int px = (h >> 4) % Math.max(1, width) + (int) (Math.sin(t * (5 + h % 6) + k) * sway);
            int py = -14 + (int) (t * (height + 28));
            if (cookies && k % 7 == 1) {
                head(g, px, py, 2);                             // secret : la tête de Mr_Cookie_112
            } else if (cookies && k % 3 == 0) {
                cookie(g, px, py, k);                           // secret : des cookies tombent aussi
            } else if (k % 5 == 0) {
                // ruban : une bande qui ondule
                int len = 10 + h % 9;
                for (int i = 0; i < len; i++) {
                    int rx = px + (int) Math.round(Math.sin((i + t * 30) * 0.7) * 2);
                    g.fill(rx, py - i, rx + 2, py - i + 1, color);
                }
            } else {
                // confetti : un petit carré qui tourne en tombant
                int w = 2 + h % 2, hh = 2 + (h >> 3) % 2;
                if (((int) (t * (14 + h % 10)) + k) % 2 == 0) { int tmp = w; w = hh; hh = tmp; }
                if (((int) (t * 9) + k) % 4 == 0) hh = 1; // vu par la tranche
                g.fill(px, py, px + w, py + hh, color);
            }
        }
    }

    /** Petit cookie pixel (pâte dorée, pépites de chocolat). */
    public static void cookie(GuiGraphicsExtractor g, int x, int y, int seed) {
        String[] px = {".####.", "#c##c#", "######", "##c###", "#c##c#", ".####."};
        Pixels pix = new Pixels(g, 2); // pixels de 2 : un cookie de 12 × 12
        for (int r = 0; r < 6; r++)
            for (int c = 0; c < 6; c++) {
                char ch = px[r].charAt(c);
                if (ch == '.') continue;
                pix.px(x + c * 2, y + r * 2, ch == 'c' ? 0xFF4A2A12 : 0xFFC98A3E);
            }
        pix.flush();
    }
}
