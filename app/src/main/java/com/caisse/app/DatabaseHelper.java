package com.caisse.app;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.util.ArrayList;
import java.util.List;

/**
 * Gestionnaire de base de données SQLite locale.
 *
 * Corrections de stabilité v7 :
 *
 *  1. db.close() dans le finally d'une transaction pouvait crasher si
 *     getWritableDatabase() avait levé une exception (db non initialisée).
 *     Solution : déplacer db.close() HORS du finally de transaction, avec
 *     une vérification db != null.
 *
 *  2. Curseurs non fermés en cas d'exception dans la boucle de lecture.
 *     Solution : try/finally systématique autour de chaque Cursor.
 *
 *  3. sauvegarderLignesOnglet appelée avec idOnglet < 0 (onglet pas encore
 *     persisté) → contrainte de clé étrangère violée → crash SQLite.
 *     Solution : guard clause en tête de méthode.
 *
 *  4. chargerOnglets : la base interne pouvait rester ouverte si la boucle
 *     interne (getLignesVente) ouvrait une 2e connexion pendant qu'on lisait.
 *     Solution : lire toutes les données en une seule connexion.
 */
public class DatabaseHelper extends SQLiteOpenHelper {

    private static final String NOM_BASE     = "caisse.db";
    private static final int    VERSION_BASE = 3;

    // ── Table produits ────────────────────────────────────────────────────────
    public static final String TABLE_PRODUITS = "produits";
    public static final String COL_ID         = "_id";
    public static final String COL_NOM        = "nom";
    public static final String COL_PRIX       = "prix";

    private static final String SQL_PRODUITS =
        "CREATE TABLE " + TABLE_PRODUITS + " (" +
        COL_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
        COL_NOM + " TEXT NOT NULL, " +
        COL_PRIX + " REAL NOT NULL);";

    // ── Table historique_ventes ───────────────────────────────────────────────
    public static final String TABLE_VENTES           = "historique_ventes";
    public static final String COL_VENTE_ID           = "_id";
    public static final String COL_VENTE_TIMESTAMP    = "timestamp_ms";
    public static final String COL_VENTE_NOM_CLIENT   = "nom_client";
    public static final String COL_VENTE_TOTAL        = "total_vente";
    public static final String COL_VENTE_MONTANT_RECU = "montant_recu";
    public static final String COL_VENTE_MONNAIE      = "monnaie_rendue";
    public static final String COL_VENTE_NB_ARTICLES  = "nombre_articles";

    private static final String SQL_VENTES =
        "CREATE TABLE " + TABLE_VENTES + " (" +
        COL_VENTE_ID           + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
        COL_VENTE_TIMESTAMP    + " INTEGER NOT NULL, " +
        COL_VENTE_NOM_CLIENT   + " TEXT NOT NULL, " +
        COL_VENTE_TOTAL        + " REAL NOT NULL, " +
        COL_VENTE_MONTANT_RECU + " REAL NOT NULL, " +
        COL_VENTE_MONNAIE      + " REAL NOT NULL, " +
        COL_VENTE_NB_ARTICLES  + " INTEGER NOT NULL);";

    // ── Table lignes_ventes ───────────────────────────────────────────────────
    public static final String TABLE_LIGNES_VENTES      = "lignes_ventes";
    public static final String COL_LIGNE_ID             = "_id";
    public static final String COL_LIGNE_ID_VENTE       = "id_vente";
    public static final String COL_LIGNE_NOM_PRODUIT    = "nom_produit";
    public static final String COL_LIGNE_PRIX_UNITAIRE  = "prix_unitaire";
    public static final String COL_LIGNE_QUANTITE       = "quantite";
    public static final String COL_LIGNE_SOUS_TOTAL     = "sous_total";

    private static final String SQL_LIGNES_VENTES =
        "CREATE TABLE " + TABLE_LIGNES_VENTES + " (" +
        COL_LIGNE_ID            + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
        COL_LIGNE_ID_VENTE      + " INTEGER NOT NULL, " +
        COL_LIGNE_NOM_PRODUIT   + " TEXT NOT NULL, " +
        COL_LIGNE_PRIX_UNITAIRE + " REAL NOT NULL, " +
        COL_LIGNE_QUANTITE      + " INTEGER NOT NULL, " +
        COL_LIGNE_SOUS_TOTAL    + " REAL NOT NULL, " +
        "FOREIGN KEY(" + COL_LIGNE_ID_VENTE + ") REFERENCES " +
        TABLE_VENTES + "(" + COL_VENTE_ID + ") ON DELETE CASCADE);";

    // ── Table onglets_en_cours ────────────────────────────────────────────────
    public static final String TABLE_ONGLETS      = "onglets_en_cours";
    public static final String COL_ONGLET_ID      = "_id";
    public static final String COL_ONGLET_NOM     = "nom_client";
    public static final String COL_ONGLET_ORDRE   = "ordre_affichage";

    private static final String SQL_ONGLETS =
        "CREATE TABLE " + TABLE_ONGLETS + " (" +
        COL_ONGLET_ID    + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
        COL_ONGLET_NOM   + " TEXT NOT NULL, " +
        COL_ONGLET_ORDRE + " INTEGER NOT NULL DEFAULT 0);";

    // ── Table lignes_onglets ──────────────────────────────────────────────────
    public static final String TABLE_LIGNES_ONGLETS   = "lignes_onglets";
    public static final String COL_LO_ID              = "_id";
    public static final String COL_LO_ID_ONGLET       = "id_onglet";
    public static final String COL_LO_ID_PRODUIT      = "id_produit";
    public static final String COL_LO_NOM_PRODUIT     = "nom_produit";
    public static final String COL_LO_PRIX_UNITAIRE   = "prix_unitaire";
    public static final String COL_LO_QUANTITE        = "quantite";

    private static final String SQL_LIGNES_ONGLETS =
        "CREATE TABLE " + TABLE_LIGNES_ONGLETS + " (" +
        COL_LO_ID            + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
        COL_LO_ID_ONGLET     + " INTEGER NOT NULL, " +
        COL_LO_ID_PRODUIT    + " INTEGER NOT NULL, " +
        COL_LO_NOM_PRODUIT   + " TEXT NOT NULL, " +
        COL_LO_PRIX_UNITAIRE + " REAL NOT NULL, " +
        COL_LO_QUANTITE      + " INTEGER NOT NULL, " +
        "FOREIGN KEY(" + COL_LO_ID_ONGLET + ") REFERENCES " +
        TABLE_ONGLETS + "(" + COL_ONGLET_ID + ") ON DELETE CASCADE);";

    public DatabaseHelper(Context context) {
        super(context, NOM_BASE, null, VERSION_BASE);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL(SQL_PRODUITS);
        db.execSQL(SQL_VENTES);
        db.execSQL(SQL_LIGNES_VENTES);
        db.execSQL(SQL_ONGLETS);
        db.execSQL(SQL_LIGNES_ONGLETS);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int ancienneVersion, int nouvelleVersion) {
        if (ancienneVersion < 2) {
            db.execSQL(SQL_VENTES);
            db.execSQL(SQL_LIGNES_VENTES);
        }
        if (ancienneVersion < 3) {
            db.execSQL(SQL_ONGLETS);
            db.execSQL(SQL_LIGNES_ONGLETS);
        }
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        db.setForeignKeyConstraintsEnabled(true);
    }

    // =========================================================================
    //  PRODUITS
    // =========================================================================

    public long ajouterProduit(String nom, double prix) {
        SQLiteDatabase db = this.getWritableDatabase();
        try {
            ContentValues v = new ContentValues();
            v.put(COL_NOM, nom);
            v.put(COL_PRIX, prix);
            return db.insert(TABLE_PRODUITS, null, v);
        } finally {
            db.close();
        }
    }

    public int modifierProduit(long id, String nom, double prix) {
        SQLiteDatabase db = this.getWritableDatabase();
        try {
            ContentValues v = new ContentValues();
            v.put(COL_NOM, nom);
            v.put(COL_PRIX, prix);
            return db.update(TABLE_PRODUITS, v, COL_ID + "=?",
                    new String[]{String.valueOf(id)});
        } finally {
            db.close();
        }
    }

    public void supprimerProduit(long id) {
        SQLiteDatabase db = this.getWritableDatabase();
        try {
            db.delete(TABLE_PRODUITS, COL_ID + "=?", new String[]{String.valueOf(id)});
        } finally {
            db.close();
        }
    }

    public List<Produit> getTousProduits(String ordreSQL) {
        List<Produit>  liste = new ArrayList<>();
        SQLiteDatabase db    = this.getReadableDatabase();
        Cursor         c     = null;
        try {
            c = db.query(TABLE_PRODUITS, null, null, null, null, null, ordreSQL);
            if (c.moveToFirst()) {
                do {
                    liste.add(new Produit(
                        c.getLong(c.getColumnIndexOrThrow(COL_ID)),
                        c.getString(c.getColumnIndexOrThrow(COL_NOM)),
                        c.getDouble(c.getColumnIndexOrThrow(COL_PRIX))
                    ));
                } while (c.moveToNext());
            }
        } finally {
            if (c != null) c.close();
            db.close();
        }
        return liste;
    }

    public List<Produit> getTousProduits() {
        return getTousProduits(COL_NOM + " ASC");
    }

    public int getNombreProduits() {
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor         c  = null;
        try {
            c = db.rawQuery("SELECT COUNT(*) FROM " + TABLE_PRODUITS, null);
            return c.moveToFirst() ? c.getInt(0) : 0;
        } finally {
            if (c != null) c.close();
            db.close();
        }
    }

    // =========================================================================
    //  HISTORIQUE DES VENTES
    // =========================================================================

    public long enregistrerVente(String nomClient, double total,
                                  double montantRecu, double monnaie,
                                  List<LigneCommande> lignes) {
        SQLiteDatabase db      = this.getWritableDatabase();
        long           idVente = -1;
        // CORRECTION 1 : db.close() hors du finally de transaction
        try {
            db.beginTransaction();
            try {
                ContentValues vv = new ContentValues();
                vv.put(COL_VENTE_TIMESTAMP,    System.currentTimeMillis());
                vv.put(COL_VENTE_NOM_CLIENT,   nomClient);
                vv.put(COL_VENTE_TOTAL,        total);
                vv.put(COL_VENTE_MONTANT_RECU, montantRecu);
                vv.put(COL_VENTE_MONNAIE,      monnaie);
                vv.put(COL_VENTE_NB_ARTICLES,  lignes.size());
                idVente = db.insert(TABLE_VENTES, null, vv);

                if (idVente != -1) {
                    for (LigneCommande ligne : lignes) {
                        ContentValues vl = new ContentValues();
                        vl.put(COL_LIGNE_ID_VENTE,      idVente);
                        vl.put(COL_LIGNE_NOM_PRODUIT,   ligne.getProduit().getNom());
                        vl.put(COL_LIGNE_PRIX_UNITAIRE, ligne.getProduit().getPrix());
                        vl.put(COL_LIGNE_QUANTITE,      ligne.getQuantite());
                        vl.put(COL_LIGNE_SOUS_TOTAL,    ligne.getSousTotal());
                        db.insert(TABLE_LIGNES_VENTES, null, vl);
                    }
                    db.setTransactionSuccessful();
                }
            } finally {
                db.endTransaction();
            }
        } finally {
            db.close();
        }
        return idVente;
    }

    public List<VenteHistorique> getToutesVentes() {
        List<VenteHistorique> liste = new ArrayList<>();
        SQLiteDatabase        db    = this.getReadableDatabase();
        Cursor                c     = null;
        try {
            c = db.query(TABLE_VENTES, null, null, null, null, null,
                    COL_VENTE_TIMESTAMP + " DESC");
            if (c.moveToFirst()) {
                do {
                    liste.add(new VenteHistorique(
                        c.getLong(c.getColumnIndexOrThrow(COL_VENTE_ID)),
                        c.getLong(c.getColumnIndexOrThrow(COL_VENTE_TIMESTAMP)),
                        c.getString(c.getColumnIndexOrThrow(COL_VENTE_NOM_CLIENT)),
                        c.getDouble(c.getColumnIndexOrThrow(COL_VENTE_TOTAL)),
                        c.getDouble(c.getColumnIndexOrThrow(COL_VENTE_MONTANT_RECU)),
                        c.getDouble(c.getColumnIndexOrThrow(COL_VENTE_MONNAIE)),
                        c.getInt(c.getColumnIndexOrThrow(COL_VENTE_NB_ARTICLES))
                    ));
                } while (c.moveToNext());
            }
        } finally {
            if (c != null) c.close();
            db.close();
        }
        return liste;
    }

    public List<LigneVenteHistorique> getLignesVente(long idVente) {
        List<LigneVenteHistorique> lignes = new ArrayList<>();
        SQLiteDatabase             db     = this.getReadableDatabase();
        Cursor                     c      = null;
        try {
            c = db.query(TABLE_LIGNES_VENTES, null,
                    COL_LIGNE_ID_VENTE + "=?",
                    new String[]{String.valueOf(idVente)},
                    null, null, null);
            if (c.moveToFirst()) {
                do {
                    lignes.add(new LigneVenteHistorique(
                        c.getLong(c.getColumnIndexOrThrow(COL_LIGNE_ID)),
                        idVente,
                        c.getString(c.getColumnIndexOrThrow(COL_LIGNE_NOM_PRODUIT)),
                        c.getDouble(c.getColumnIndexOrThrow(COL_LIGNE_PRIX_UNITAIRE)),
                        c.getInt(c.getColumnIndexOrThrow(COL_LIGNE_QUANTITE)),
                        c.getDouble(c.getColumnIndexOrThrow(COL_LIGNE_SOUS_TOTAL))
                    ));
                } while (c.moveToNext());
            }
        } finally {
            if (c != null) c.close();
            db.close();
        }
        return lignes;
    }

    public int getNombreVentes() {
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor         c  = null;
        try {
            c = db.rawQuery("SELECT COUNT(*) FROM " + TABLE_VENTES, null);
            return c.moveToFirst() ? c.getInt(0) : 0;
        } finally {
            if (c != null) c.close();
            db.close();
        }
    }

    public void supprimerToutHistorique() {
        SQLiteDatabase db = this.getWritableDatabase();
        try {
            db.delete(TABLE_VENTES, null, null);
        } finally {
            db.close();
        }
    }

    // =========================================================================
    //  ONGLETS EN COURS
    // =========================================================================

    public long sauvegarderOnglet(OngletCommande onglet, int ordre) {
        SQLiteDatabase db = this.getWritableDatabase();
        try {
            ContentValues v = new ContentValues();
            v.put(COL_ONGLET_NOM,   onglet.getNomClient());
            v.put(COL_ONGLET_ORDRE, ordre);
            if (onglet.getId() >= 0) {
                db.update(TABLE_ONGLETS, v, COL_ONGLET_ID + "=?",
                        new String[]{String.valueOf(onglet.getId())});
                return onglet.getId();
            } else {
                return db.insert(TABLE_ONGLETS, null, v);
            }
        } finally {
            db.close();
        }
    }

    /**
     * Sauvegarder les lignes d'un onglet.
     * CORRECTION 3 : guard clause si idOnglet < 0 (onglet pas encore persisté).
     */
    public void sauvegarderLignesOnglet(long idOnglet, List<LigneCommande> lignes) {
        // Ne rien faire si l'onglet n'est pas encore enregistré en base
        if (idOnglet < 0) return;

        SQLiteDatabase db = this.getWritableDatabase();
        try {
            db.beginTransaction();
            try {
                // Supprimer les anciennes lignes de cet onglet
                db.delete(TABLE_LIGNES_ONGLETS, COL_LO_ID_ONGLET + "=?",
                        new String[]{String.valueOf(idOnglet)});
                // Réinsérer toutes les lignes courantes
                for (LigneCommande ligne : lignes) {
                    ContentValues v = new ContentValues();
                    v.put(COL_LO_ID_ONGLET,     idOnglet);
                    v.put(COL_LO_ID_PRODUIT,    ligne.getProduit().getId());
                    v.put(COL_LO_NOM_PRODUIT,   ligne.getProduit().getNom());
                    v.put(COL_LO_PRIX_UNITAIRE, ligne.getProduit().getPrix());
                    v.put(COL_LO_QUANTITE,      ligne.getQuantite());
                    db.insert(TABLE_LIGNES_ONGLETS, null, v);
                }
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }
        } finally {
            db.close();
        }
    }

    public void supprimerOnglet(long idOnglet) {
        SQLiteDatabase db = this.getWritableDatabase();
        try {
            db.delete(TABLE_ONGLETS, COL_ONGLET_ID + "=?",
                    new String[]{String.valueOf(idOnglet)});
        } finally {
            db.close();
        }
    }

    public void supprimerTousOnglets() {
        SQLiteDatabase db = this.getWritableDatabase();
        try {
            db.delete(TABLE_ONGLETS, null, null);
        } finally {
            db.close();
        }
    }

    /**
     * Charger tous les onglets en cours depuis SQLite.
     * CORRECTION 4 : utiliser une seule connexion pour lire onglets ET leurs
     * lignes, évitant les conflits de verrous entre deux getReadableDatabase().
     */
    public List<OngletCommande> chargerOnglets() {
        List<OngletCommande> onglets = new ArrayList<>();
        SQLiteDatabase       db      = this.getReadableDatabase();
        Cursor               co      = null;
        try {
            co = db.query(TABLE_ONGLETS, null, null, null, null, null,
                    COL_ONGLET_ORDRE + " ASC");
            if (co.moveToFirst()) {
                do {
                    long   id  = co.getLong(co.getColumnIndexOrThrow(COL_ONGLET_ID));
                    String nom = co.getString(co.getColumnIndexOrThrow(COL_ONGLET_NOM));
                    OngletCommande onglet = new OngletCommande(id, nom);

                    // CORRECTION 4 : lire les lignes avec la MÊME connexion db
                    Cursor cl = null;
                    try {
                        cl = db.query(TABLE_LIGNES_ONGLETS, null,
                                COL_LO_ID_ONGLET + "=?",
                                new String[]{String.valueOf(id)},
                                null, null, null);
                        if (cl.moveToFirst()) {
                            do {
                                long   idProd = cl.getLong(
                                        cl.getColumnIndexOrThrow(COL_LO_ID_PRODUIT));
                                String nomP   = cl.getString(
                                        cl.getColumnIndexOrThrow(COL_LO_NOM_PRODUIT));
                                double prix   = cl.getDouble(
                                        cl.getColumnIndexOrThrow(COL_LO_PRIX_UNITAIRE));
                                int    qte    = cl.getInt(
                                        cl.getColumnIndexOrThrow(COL_LO_QUANTITE));
                                onglet.getLignes().add(
                                        new LigneCommande(new Produit(idProd, nomP, prix), qte));
                            } while (cl.moveToNext());
                        }
                    } finally {
                        if (cl != null) cl.close();
                    }
                    onglets.add(onglet);
                } while (co.moveToNext());
            }
        } finally {
            if (co != null) co.close();
            db.close();
        }
        return onglets;
    }

    public int getNombreOnglets() {
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor         c  = null;
        try {
            c = db.rawQuery("SELECT COUNT(*) FROM " + TABLE_ONGLETS, null);
            return c.moveToFirst() ? c.getInt(0) : 0;
        } finally {
            if (c != null) c.close();
            db.close();
        }
    }
}
