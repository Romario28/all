package com.caisse.app;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/**
 * Classe utilitaire pour le formatage des prix en Ariary (Ar).
 * Format : "1 000 Ar", "23 100 Ar" (espace comme séparateur de milliers).
 * Classe statique réutilisable dans tout le projet.
 */
public class UtilPrix {

    private static final DecimalFormat FORMATEUR;

    static {
        DecimalFormatSymbols symboles = new DecimalFormatSymbols(Locale.FRANCE);
        symboles.setGroupingSeparator('\u00A0'); // espace insécable
        FORMATEUR = new DecimalFormat("#,##0", symboles);
    }

    /**
     * Formater un prix entier en Ariary. Ex : 23100 → "23 100 Ar"
     */
    public static String formatPrix(int prix) {
        return FORMATEUR.format(prix) + " Ar";
    }

    /**
     * Formater un prix décimal en Ariary (arrondi). Ex : 23100.0 → "23 100 Ar"
     */
    public static String formatPrix(double prix) {
        return FORMATEUR.format(Math.round(prix)) + " Ar";
    }

    /**
     * Formater un montant manquant. Ex : 500.0 → "MANQUE : 500 Ar"
     */
    public static String formatManque(double manque) {
        return "MANQUE : " + formatPrix(manque);
    }
}
