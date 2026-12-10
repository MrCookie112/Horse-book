package com.horsebook;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Petits dessins en pixel art : montures (16 x 12) et icônes des onglets (9 x 9). */
public final class HorsePixelArt {

    private HorsePixelArt() {}

    public static final int W = 16;
    public static final int H = 12;

    // H = tête, E = oeil, M = crinière, B = corps, T = queue, L = jambe, F = sabot, A = oreille, N = cou, U = bosse
    private static final String[] HORSE = {
            "..MM............",
            ".HHMM...........",
            "HEHHM...........",
            "HHHHMM..........",
            "..HHMBBBBBBBBBT.",
            "...HBBBBBBBBBBTT",
            "....BBBBBBBBBB.T",
            "....BBBBBBBBBB.T",
            "....LL......LL..",
            "....LL......LL..",
            "....LL......LL..",
            "....FF......FF..",
    };
    private static final String[] DONKEY = {
            ".A.A............",
            ".AHAM...........",
            "HEHHM...........",
            "HHHHMM..........",
            "..HHMBBBBBBBBBT.",
            "...HBBBBBBBBBBT.",
            "....BBBBBBBBBB.T",
            "....BBBBBBBBBB..",
            "....LL......LL..",
            "....LL......LL..",
            "....LL......LL..",
            "....FF......FF..",
    };
    private static final String[] LLAMA = {
            "..A.A...........",
            ".HHHH...........",
            "HEHHH...........",
            ".HHHH...........",
            "..NNN...........",
            "..NNN...........",
            "..NNBBBBBBBBT...",
            "..BBBBBBBBBBTT..",
            "...BBBBBBBBB....",
            "...LL.....LL....",
            "...LL.....LL....",
            "...FF.....FF....",
    };
    private static final String[] CAMEL = {
            "................",
            ".HHH............",
            "HEHHM...........",
            "HHHHM....UUU....",
            "..NNM...UUUUU...",
            "..NNM..UUUUUUU..",
            "..NNBBBBBBBBBBT.",
            "...BBBBBBBBBBBT.",
            "...BBBBBBBBBBB.T",
            "....LL......LL..",
            "....LL......LL..",
            "....FF......FF..",
    };

    /** Dessine la monture d'une fiche (cheval, âne, lama, chameau…). */
    public static void drawRecord(GuiGraphicsExtractor g, int x, int y, int scale, HorseRecord r) {
        if (r.rug && HorseInfo.isLlama(r.species)) {
            int c = 0xFF000000 | HorseInfo.LLAMA_RGB[Math.max(0, Math.min(3, r.variant))];
            shape(g, x, y, scale, LLAMA, c, darker(c), 0, true);
            return;
        }
        drawSpecies(g, x, y, scale, r.species, r.color, r.marking, r.variant);
    }

    public static void drawSpecies(GuiGraphicsExtractor g, int x, int y, int scale, String species, int color, int marking, int variant) {
        String s = species == null ? HorseInfo.HORSE : species;
        switch (s) {
            case "minecraft:donkey" -> shape(g, x, y, scale, DONKEY, 0xFF8B7D6B, 0xFF4A3F33, 0, false);
            case "minecraft:mule" -> shape(g, x, y, scale, DONKEY, 0xFF6B4A2F, 0xFF2E1E12, 0, false);
            case "minecraft:skeleton_horse" -> shape(g, x, y, scale, HORSE, 0xFFD8D8C8, 0xFFA8A898, 5, false);
            case "minecraft:zombie_horse" -> shape(g, x, y, scale, HORSE, 0xFF5E8C4A, 0xFF3B5A2C, 0, false);
            case "minecraft:llama", "minecraft:trader_llama" -> {
                int c = 0xFF000000 | HorseInfo.LLAMA_RGB[Math.max(0, Math.min(3, variant))];
                shape(g, x, y, scale, LLAMA, c, darker(c), 0, s.equals("minecraft:trader_llama"));
            }
            case "minecraft:camel" -> shape(g, x, y, scale, CAMEL, 0xFFC9A26B, 0xFF8E6E43, 0, false);
            case "minecraft:camel_husk" -> shape(g, x, y, scale, CAMEL, 0xFF9E8A6A, 0xFF5E5040, 0, false);
            default -> draw(g, x, y, scale, color, marking);
        }
    }

    private static int brightness(int c) {
        return (((c >> 16) & 0xFF) * 3 + ((c >> 8) & 0xFF) * 6 + (c & 0xFF)) / 10;
    }

    private static int darker(int c) {
        int r = ((c >> 16) & 0xFF) * 3 / 4, gr = ((c >> 8) & 0xFF) * 3 / 4, b = (c & 0xFF) * 3 / 4;
        return 0xFF000000 | r << 16 | gr << 8 | b;
    }

    /** Cheval d'une seule couleur (pour les dorures et les ombres). */
    public static void silhouette(GuiGraphicsExtractor g, int x, int y, int scale, int color) {
        Pixels pix = new Pixels(g, scale);
        for (int row = 0; row < H; row++) {
            for (int col = 0; col < W; col++) {
                char c = HORSE[row].charAt(col);
                if (c == '.' || c == 'E') continue;
                pix.px(x + col * scale, y + row * scale, color);
            }
        }
        pix.flush();
    }

    /** Ombre d'une seule couleur pour n'importe quelle espèce (monture pas encore trouvée). */
    public static void speciesSilhouette(GuiGraphicsExtractor g, int x, int y, int scale, String species, int color) {
        String s = species == null ? HorseInfo.HORSE : species;
        String[] shape = switch (s) {
            case "minecraft:donkey", "minecraft:mule" -> DONKEY;
            case "minecraft:llama", "minecraft:trader_llama" -> LLAMA;
            case "minecraft:camel", "minecraft:camel_husk" -> CAMEL;
            default -> HORSE;
        };
        Pixels pix = new Pixels(g, scale);
        for (int row = 0; row < H; row++) {
            for (int i = 0; i < W; i++) {
                int col = mirror ? W - 1 - i : i;
                char c = shape[row].charAt(col);
                if (c == '.' || c == 'E') continue;
                pix.px(x + i * scale, y + row * scale, color);
            }
        }
        pix.flush();
    }

    /** Vrai si le pixel (col, row) du cheval est plein. */
    public static boolean filled(int col, int row) {
        return HORSE[row].charAt(col) != '.';
    }

    /** Pour le code-barres : hauteur de la silhouette dans chaque colonne (0 = vide). */

    /** Quand vrai, le prochain dessin est retourné (le cheval regarde à gauche). */
    private static boolean mirror = false;
    /** Petite vie pour le grand cheval de la Collection : queue qui bat (-1, 0, +1) et clignement d'yeux. */
    public static int tailSwish = 0;
    public static boolean blink = false;

    /** Cheval tourné vers la gauche. */
    public static void drawMirrored(GuiGraphicsExtractor g, int x, int y, int scale, int color, int marking) {
        mirror = true;
        try {
            draw(g, x, y, scale, color, marking);
        } finally {
            mirror = false;
        }
    }

    /** Dessin d'un cheval avec sa couleur et ses marques. */
    public static void draw(GuiGraphicsExtractor g, int x, int y, int scale, int color, int marking) {
        int coat = 0xFF000000 | HorseInfo.COAT_RGB[Math.max(0, Math.min(6, color))];
        int mane = 0xFF000000 | HorseInfo.MANE_RGB[Math.max(0, Math.min(6, color))];
        shape(g, x, y, scale, HORSE, coat, mane, marking, false);
    }

    /**
     * marking : 0 rien, 1 balzanes, 2 pie, 3 taches blanches, 4 taches noires, 5 côtes (squelette).
     */
    private static void shape(GuiGraphicsExtractor g, int x, int y, int scale, String[] shape,
                              int coat, int mane, int marking, boolean rug) {
        int white = 0xFFF8F8F8;
        int black = 0xFF101010;
        Pixels pix = new Pixels(g, scale);
        for (int row = 0; row < H; row++) {
            String line = shape[row];
            for (int i = 0; i < W; i++) {
                int col = mirror ? W - 1 - i : i; // en miroir on lit la ligne à l'envers : les pixels restent dans l'ordre
                char c = line.charAt(col);
                if (c == '.') continue;

                int argb = switch (c) {
                    case 'M', 'T', 'A' -> mane;
                    case 'E' -> 0xFF000000;
                    case 'F' -> 0xFF3A3A3A;
                    default -> coat;
                };

                boolean bodyLike = c == 'B' || c == 'H';
                switch (marking) {
                    case 1 -> {
                        if (c == 'L' && row >= 9) argb = white;
                        if (c == 'H' && col == 0) argb = white;
                    }
                    case 2 -> {
                        if (c == 'B' && (col >= 8 && col <= 11 || row >= 6 && col <= 6)) argb = white;
                        if (c == 'L' && row >= 9) argb = white;
                    }
                    case 3 -> {
                        if (bodyLike && (col * 3 + row * 5) % 7 == 0) argb = white;
                    }
                    case 4 -> {
                        if (bodyLike && (col * 3 + row * 5) % 7 == 0) argb = black;
                    }
                    case 5 -> {
                        if (c == 'B' && col % 2 == 0 && row >= 5 && row <= 6) argb = 0xFF707064;
                        if (c == 'E') argb = 0xFF202020;
                    }
                    default -> { }
                }
                if (rug && c == 'B' && row <= 7) argb = (col % 2 == 0) ? 0xFF2E5FA8 : 0xFFD8B23A;

                if (c == 'E' && brightness(coat) < 70) argb = 0xFF8C9BAA; // tête noire : oeil gris-bleu (ni noir, ni blanc comme le museau)
                if (blink && c == 'E') argb = coat;
                // la queue ne bouge que vers le corps (sinon elle se détache)
                int swish = (c == 'T' && row >= 6) ? Math.min(0, tailSwish) : 0;
                int px = x + ((mirror ? W - 1 - col : col) + swish) * scale;
                int py = y + row * scale;
                pix.px(px, py, argb);
            }
        }
        pix.flush();
    }

    private static final String[][] ICONS = {
            { // 0 livre (sommaire)
                    "#########",
                    "#...#...#",
                    "#.#.#.#.#",
                    "#...#...#",
                    "#.#.#.#.#",
                    "#...#...#",
                    "#.#.#.#.#",
                    "#...#...#",
                    "#########",
            },
            { // 1 liste
                    "#.#######",
                    ".........",
                    "#.#######",
                    ".........",
                    "#.#######",
                    ".........",
                    "#.#######",
                    ".........",
                    "#.#####..",
            },
            { // 2 coeur
                    ".##...##.",
                    "####.####",
                    "#########",
                    "#########",
                    ".#######.",
                    "..#####..",
                    "...###...",
                    "....#....",
                    ".........",
            },
            { // 3 coffre (archives)
                    ".#######.",
                    "#.......#",
                    "#.......#",
                    "#########",
                    "#...#...#",
                    "#..###..#",
                    "#.......#",
                    "#.......#",
                    "#########",
            },
            { // 4 engrenage
                    "...#.#...",
                    ".#######.",
                    ".##...##.",
                    "##.....##",
                    ".#.....#.",
                    "##.....##",
                    ".##...##.",
                    ".#######.",
                    "...#.#...",
            },
            { // 5 loupe
                    ".####....",
                    "#....#...",
                    "#....#...",
                    "#....#...",
                    "#....#...",
                    ".####....",
                    ".....##..",
                    "......##.",
                    ".......##",
            },
            { // 6 restaurer (flèche qui revient)
                    "...#.....",
                    "..##.....",
                    ".#######.",
                    "..##....#",
                    "...#....#",
                    "........#",
                    ".#......#",
                    ".########",
                    ".........",
            },
            { // 7 remise à zéro (flèche circulaire)
                    "..####.#.",
                    ".#....##.",
                    "#....###.",
                    "#........",
                    "#.......#",
                    "#.......#",
                    ".#.....#.",
                    "..#####..",
                    ".........",
            },
            { // 8 filtres (entonnoir)
                    "#########",
                    ".#######.",
                    "..#####..",
                    "...###...",
                    "...###...",
                    "...###...",
                    "...###...",
                    "....#....",
                    ".........",
            },
            { // 9 graphique (statistiques)
                    ".......##",
                    ".......##",
                    "....##.##",
                    "....##.##",
                    ".##.##.##",
                    ".##.##.##",
                    ".##.##.##",
                    ".........",
                    "#########",
            },
    };

    public static final int ICON_BOOK = 0, ICON_LIST = 1, ICON_HEART = 2, ICON_CHEST = 3, ICON_GEAR = 4, ICON_SEARCH = 5,
            ICON_RESTORE = 6, ICON_RESET = 7, ICON_FILTER = 8, ICON_CHART = 9;

    public static void icon(GuiGraphicsExtractor g, int x, int y, int which, int color) {
        String[] icon = ICONS[which];
        for (int row = 0; row < icon.length; row++) {
            for (int col = 0; col < icon[row].length(); col++) {
                if (icon[row].charAt(col) == '#') g.fill(x + col, y + row, x + col + 1, y + row + 1, color);
            }
        }
    }
}
