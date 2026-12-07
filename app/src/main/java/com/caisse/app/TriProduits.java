package com.caisse.app;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Utilitaire pour la gestion du tri des produits.
 * Le tri choisi est mémorisé en SharedPreferences et partagé entre
 * l'écran de vente (grille) et l'écran paramètres (liste).
 */
public class TriProduits {

    private static final String PREFS_NOM = "caisse_prefs";
    private static final String PREFS_CLE = "tri_produits";

    public static final int TRI_NOM_ASC   = 0;
    public static final int TRI_NOM_DESC  = 1;
    public static final int TRI_PRIX_ASC  = 2;
    public static final int TRI_PRIX_DESC = 3;

    /** Sauvegarder le tri choisi dans SharedPreferences. */
    public static void sauvegarderTri(Context context, int tri) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NOM, Context.MODE_PRIVATE);
        prefs.edit().putInt(PREFS_CLE, tri).apply();
    }

    /** Lire le tri actuellement mémorisé (TRI_NOM_ASC par défaut). */
    public static int getTriActuel(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NOM, Context.MODE_PRIVATE);
        return prefs.getInt(PREFS_CLE, TRI_NOM_ASC);
    }

    /** Convertir la constante de tri en clause ORDER BY SQL. */
    public static String getOrdreSQL(Context context) {
        int tri = getTriActuel(context);
        switch (tri) {
            case TRI_NOM_DESC:  return DatabaseHelper.COL_NOM  + " DESC";
            case TRI_PRIX_ASC:  return DatabaseHelper.COL_PRIX + " ASC";
            case TRI_PRIX_DESC: return DatabaseHelper.COL_PRIX + " DESC";
            case TRI_NOM_ASC:
            default:            return DatabaseHelper.COL_NOM  + " ASC";
        }
    }
}
