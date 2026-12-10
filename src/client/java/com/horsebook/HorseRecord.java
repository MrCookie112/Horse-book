package com.horsebook;

/** Une monture enregistrée dans le carnet. */
public class HorseRecord {
    public String id = "";          // UUID de l'entité (ou "manuel-..." pour une saisie à la main)
    public String species = HorseInfo.HORSE;
    public String name = "";
    /** Dernier nom vu en jeu (étiquette) : sert à suivre les changements de nom. */
    public String gameName = "";
    public int color = 0;           // chevaux : couleur 0-6
    public int marking = 0;         // chevaux : marques 0-4
    public int variant = -1;        // lamas : couleur 0-3
    public int strength = 0;        // lamas : force 1-5
    public boolean rug = false;     // lama avec un tapis (ex-lama de marchand)
    public double ridden = 0;       // mètres parcourus sur son dos
    public double speed = 0;        // blocs / seconde
    public double jump = 0;         // blocs
    public double hearts = 0;       // coeurs
    public String notes = "";
    public boolean favorite = false;
    public long addedAt = 0;

    public boolean hasPos = false;
    public double x, y, z;
    public String dim = "";
    public long lastSeen = 0;
    public boolean leashed = false;

    public boolean archived = false;
    public String archiveReason = "";   // sold, given, dead, lost, released, other
    public String archiveNote = "";     // ex. nom du joueur à qui il a été vendu
    public long archivedAt = 0;

    public boolean isHorse() {
        return HorseInfo.isHorse(species);
    }

    public int coat() {
        return HorseInfo.index(color, marking);
    }

    public double score() {
        return HorseInfo.score(species, speed, jump, hearts);
    }

    /** « Alezan pie » pour un cheval, « Lama brun » / « Mule » pour les autres. */
    public String kindName() {
        if (isHorse()) return HorseInfo.name(coat());
        String s = HorseInfo.speciesName(species);
        return HorseInfo.isLlama(species) && variant >= 0 ? s + " " + HorseInfo.llamaColor(variant) : s;
    }

    public String displayName() {
        return name == null || name.isBlank() ? kindName() : name;
    }

    public boolean isManual() {
        return id.startsWith("manuel-");
    }

    /** Même « catégorie » pour classer les meilleurs : même robe, ou même espèce (+ couleur de lama). */
    public boolean sameGroup(HorseRecord o) {
        if (isHorse() != o.isHorse()) return false;
        if (isHorse()) return coat() == o.coat();
        return species.equals(o.species) && variant == o.variant;
    }

    public void archive(String reason, String note) {
        Notebook.invalidate(); // les classements changent
        archived = true;
        archiveReason = reason;
        archiveNote = note == null ? "" : note;
        archivedAt = System.currentTimeMillis();
    }

    public void restore() {
        Notebook.invalidate();
        archived = false;
        archiveReason = "";
        archiveNote = "";
    }
}
