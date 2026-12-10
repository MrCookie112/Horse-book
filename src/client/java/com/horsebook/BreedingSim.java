package com.horsebook;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * Simulation de reproduction, d'après la formule vanilla des poulains :
 * stat = moyenne des parents + écart aléatoire (plus large si les parents sont différents),
 * robe = 4/9 parent A, 4/9 parent B, 1/9 au hasard ; marques = 2/5, 2/5, 1/5.
 */
public final class BreedingSim {

    private BreedingSim() {}

    public static final int RUNS = 20000;

    public record Stat(double mean, double low, double high, double chanceBetter) {}

    public record Result(Stat speed, Stat jump, Stat hearts, Stat score, String childSpecies, boolean coats,
                         double[] coatProb, double missing) {}

    /** Espèce du petit : cheval + âne = mule, sinon l'espèce des parents (null si impossible). */
    public static String childSpecies(HorseRecord a, HorseRecord b) {
        String sa = a.species, sb = b.species;
        if (sa.equals(sb)) {
            if (sa.equals("minecraft:mule") || sa.equals("minecraft:skeleton_horse") || sa.equals("minecraft:zombie_horse")
                    || sa.equals("minecraft:camel_husk")) return null;
            return sa.equals("minecraft:trader_llama") ? "minecraft:llama" : sa;
        }
        boolean horseDonkey = (a.isHorse() && sb.equals("minecraft:donkey")) || (b.isHorse() && sa.equals("minecraft:donkey"));
        if (horseDonkey) return "minecraft:mule";
        if (HorseInfo.isLlama(sa) && HorseInfo.isLlama(sb)) return "minecraft:llama";
        return null;
    }

    /** Vrai si cette monture peut avoir des petits (pas les mules, chevaux squelettes ou zombies, chameaux momifiés). */
    public static boolean canBreed(HorseRecord r) {
        return r != null && !r.archived && childSpecies(r, r) != null;
    }

    /** Chance (en %) de chaque robe pour le poulain de 2 chevaux : couleur 4/9, 4/9, 1/9 ; marques 2/5, 2/5, 1/5. */
    public static double[] coatChances(HorseRecord a, HorseRecord b) {
        double[] colorP = new double[HorseInfo.COLOR_COUNT];
        for (int c = 0; c < colorP.length; c++) {
            colorP[c] = 1.0 / 9.0 / HorseInfo.COLOR_COUNT
                    + (c == a.color ? 4.0 / 9.0 : 0) + (c == b.color ? 4.0 / 9.0 : 0);
        }
        double[] markP = new double[HorseInfo.MARKING_COUNT];
        for (int m = 0; m < markP.length; m++) {
            markP[m] = 1.0 / 5.0 / HorseInfo.MARKING_COUNT
                    + (m == a.marking ? 2.0 / 5.0 : 0) + (m == b.marking ? 2.0 / 5.0 : 0);
        }
        double[] coat = new double[HorseInfo.TOTAL];
        for (int c = 0; c < colorP.length; c++)
            for (int m = 0; m < markP.length; m++) coat[HorseInfo.index(c, m)] = colorP[c] * markP[m] * 100.0;
        return coat;
    }

    // ---------- « Trouver le meilleur couple » ----------

    public enum Goal { STATS, NEW_COAT, BEAT }

    /** Le couple trouvé, avec la valeur de l'objectif (score moyen, chance de nouvelle robe ou de battre les parents). */
    public record Pair(HorseRecord a, HorseRecord b, double value) {}

    /**
     * Vrai si a et b sont le couple qui donne les meilleures stats pour leur bébé (à égalité près),
     * parmi toutes les montures du carnet.
     */
    public static boolean isBestStatsPair(Notebook nb, HorseRecord a, HorseRecord b) {
        String child = childSpecies(a, b);
        if (child == null || a == b) return false;
        Pair best = findBest(nb, Goal.STATS, child);
        return best != null && expectedScore(a, b, child) >= best.value() - 1e-6;
    }

    /** Score moyen du petit (calcul rapide : le petit tourne autour de la moyenne de ses parents). */
    private static double expectedScore(HorseRecord a, HorseRecord b, String child) {
        double s = (a.speed + b.speed) / 2;
        double j = HorseInfo.jumpBlocks((HorseInfo.jumpAttr(a.jump) + HorseInfo.jumpAttr(b.jump)) / 2);
        double h = (a.hearts + b.hearts) / 2;
        return HorseInfo.score(child, s, j, h);
    }

    /** Chance (en %) que le petit ait un meilleur score que ses 2 parents (petite simulation). */
    private static double beatChance(HorseRecord a, HorseRecord b, String child, int runs, Random rnd) {
        double aSpeed = a.speed / HorseInfo.SPEED_MUL, bSpeed = b.speed / HorseInfo.SPEED_MUL;
        double aJump = HorseInfo.jumpAttr(a.jump), bJump = HorseInfo.jumpAttr(b.jump);
        double aHealth = a.hearts * 2, bHealth = b.hearts * 2;
        double best = Math.max(a.score(), b.score());
        int better = 0;
        for (int i = 0; i < runs; i++) {
            double sp = offspring(aSpeed, bSpeed, HorseInfo.SPEED_ATTR_MIN, HorseInfo.SPEED_ATTR_MAX, rnd) * HorseInfo.SPEED_MUL;
            double ju = HorseInfo.jumpBlocks(offspring(aJump, bJump, HorseInfo.JUMP_ATTR_MIN, HorseInfo.JUMP_ATTR_MAX, rnd));
            double he = offspring(aHealth, bHealth, HorseInfo.HEALTH_MIN, HorseInfo.HEALTH_MAX, rnd) / 2.0;
            if (HorseInfo.score(child, sp, ju, he) > best + 1e-9) better++;
        }
        return 100.0 * better / runs;
    }

    /**
     * Cherche, parmi toutes les montures du carnet (non archivées), le couple qui répond le mieux à l'objectif.
     * baby = l'espèce du petit voulue (null = n'importe laquelle).
     * À égalité, on prend celui qui donne le meilleur score moyen. Renvoie null si aucun couple n'est possible.
     */
    public static Pair findBest(Notebook nb, Goal goal, String baby) {
        List<HorseRecord> all = new ArrayList<>();
        for (HorseRecord r : nb.active()) {
            if (!canBreed(r)) continue;
            if (goal == Goal.NEW_COAT && !r.isHorse()) continue; // seules les robes de chevaux comptent
            all.add(r);
        }
        if (goal == Goal.BEAT && all.size() > 150) {
            // beaucoup de montures : on garde les 150 meilleures (la simulation coûte plus cher)
            all.sort(java.util.Comparator.comparingDouble(HorseRecord::score).reversed());
            all = new ArrayList<>(all.subList(0, 150));
        }
        boolean[] missingCoat = new boolean[HorseInfo.TOTAL];
        for (int i = 0; i < HorseInfo.TOTAL; i++) missingCoat[i] = nb.count(i) == 0;
        Random rnd = new Random(42);
        // 1er tour : toutes les paires (simulation courte pour « battre les parents ») ; on garde les 20 meilleures
        List<double[]> scored = new ArrayList<>(); // {i, j, valeur, score moyen}
        for (int i = 0; i < all.size(); i++) {
            for (int j = i + 1; j < all.size(); j++) {
                HorseRecord a = all.get(i), b = all.get(j);
                String child = childSpecies(a, b);
                if (child == null) continue;
                if (baby != null && !baby.equals(child)) continue; // pas le bébé voulu
                double mean = expectedScore(a, b, child);
                double value = switch (goal) {
                    case STATS -> mean;
                    case NEW_COAT -> {
                        double[] coat = coatChances(a, b);
                        double m = 0;
                        for (int k = 0; k < coat.length; k++) if (missingCoat[k]) m += coat[k];
                        yield m;
                    }
                    case BEAT -> beatChance(a, b, child, 150, rnd);
                };
                scored.add(new double[]{i, j, value, mean});
            }
        }
        if (scored.isEmpty()) return null;
        java.util.Comparator<double[]> order = java.util.Comparator.<double[]>comparingDouble(e -> e[2])
                .thenComparingDouble(e -> e[3]).reversed();
        scored.sort(order);
        if (goal == Goal.BEAT) {
            // 2e tour : on refait les 20 meilleures paires avec une simulation plus précise
            List<double[]> top = new ArrayList<>(scored.subList(0, Math.min(20, scored.size())));
            for (double[] e : top) {
                HorseRecord a = all.get((int) e[0]), b = all.get((int) e[1]);
                e[2] = beatChance(a, b, childSpecies(a, b), 6000, rnd);
            }
            top.sort(order);
            scored = top;
        }
        double[] best = scored.get(0);
        return new Pair(all.get((int) best[0]), all.get((int) best[1]), best[2]);
    }

    private static double offspring(double a, double b, double min, double max, Random rnd) {
        a = Math.max(min, Math.min(max, a));
        b = Math.max(min, Math.min(max, b));
        double margin = 0.15 * (max - min);
        double spread = Math.abs(a - b) + margin * 2.0;
        double avg = (a + b) / 2.0;
        double r = (rnd.nextDouble() + rnd.nextDouble() + rnd.nextDouble()) / 3.0 - 0.5;
        double v = avg + spread * r;
        if (v > max) v = max - (v - max);
        if (v < min) v = min + (min - v);
        return Math.max(min, Math.min(max, v));
    }

    private static Stat stat(double[] values, double bestParent) {
        double[] s = values.clone();
        Arrays.sort(s);
        double sum = 0;
        int better = 0;
        for (double v : s) {
            sum += v;
            if (v > bestParent + 1e-9) better++;
        }
        return new Stat(sum / s.length, s[(int) (s.length * 0.05)], s[(int) (s.length * 0.95)],
                100.0 * better / s.length);
    }

    public static Result run(HorseRecord a, HorseRecord b, Notebook nb) {
        Random rnd = new Random();
        String child = childSpecies(a, b);
        if (child == null) child = a.species;
        double[] sp = new double[RUNS], ju = new double[RUNS], he = new double[RUNS], sc = new double[RUNS];

        double aSpeed = a.speed / HorseInfo.SPEED_MUL, bSpeed = b.speed / HorseInfo.SPEED_MUL;
        double aJump = HorseInfo.jumpAttr(a.jump), bJump = HorseInfo.jumpAttr(b.jump);
        double aHealth = a.hearts * 2, bHealth = b.hearts * 2;

        for (int i = 0; i < RUNS; i++) {
            double s = offspring(aSpeed, bSpeed, HorseInfo.SPEED_ATTR_MIN, HorseInfo.SPEED_ATTR_MAX, rnd) * HorseInfo.SPEED_MUL;
            double j = HorseInfo.jumpBlocks(offspring(aJump, bJump, HorseInfo.JUMP_ATTR_MIN, HorseInfo.JUMP_ATTR_MAX, rnd));
            double h = offspring(aHealth, bHealth, HorseInfo.HEALTH_MIN, HorseInfo.HEALTH_MAX, rnd) / 2.0;
            sp[i] = s;
            ju[i] = j;
            he[i] = h;
            sc[i] = HorseInfo.score(child, s, j, h);
        }

        // Robe : calcul exact
        double[] coat = coatChances(a, b);
        double missing = 0;
        for (int idx = 0; idx < HorseInfo.TOTAL; idx++) if (nb.count(idx) == 0) missing += coat[idx];

        boolean coats = a.isHorse() && b.isHorse();
        return new Result(
                stat(sp, Math.max(a.speed, b.speed)),
                stat(ju, Math.max(a.jump, b.jump)),
                stat(he, Math.max(a.hearts, b.hearts)),
                stat(sc, Math.max(a.score(), b.score())),
                child, coats, coat, coats ? missing : 0);
    }
}
