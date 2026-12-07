package com.caisse.app;

import java.io.Serializable;

/**
 * Modèle de données pour une ligne de détail d'une vente enregistrée.
 */
public class LigneVenteHistorique implements Serializable {

    private long id;
    private long idVente;
    private String nomProduit;
    private double prixUnitaire;
    private int quantite;
    private double sousTotal;

    public LigneVenteHistorique(long id, long idVente, String nomProduit,
                                double prixUnitaire, int quantite, double sousTotal) {
        this.id = id;
        this.idVente = idVente;
        this.nomProduit = nomProduit;
        this.prixUnitaire = prixUnitaire;
        this.quantite = quantite;
        this.sousTotal = sousTotal;
    }

    public LigneVenteHistorique(long idVente, String nomProduit,
                                double prixUnitaire, int quantite) {
        this.id = -1;
        this.idVente = idVente;
        this.nomProduit = nomProduit;
        this.prixUnitaire = prixUnitaire;
        this.quantite = quantite;
        this.sousTotal = prixUnitaire * quantite;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public long getIdVente() { return idVente; }
    public void setIdVente(long v) { this.idVente = v; }
    public String getNomProduit() { return nomProduit; }
    public void setNomProduit(String n) { this.nomProduit = n; }
    public double getPrixUnitaire() { return prixUnitaire; }
    public void setPrixUnitaire(double p) { this.prixUnitaire = p; }
    public int getQuantite() { return quantite; }
    public void setQuantite(int q) { this.quantite = q; }
    public double getSousTotal() { return sousTotal; }
    public void setSousTotal(double s) { this.sousTotal = s; }
}
