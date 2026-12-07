package com.caisse.app;

import java.io.Serializable;
import java.util.List;

/**
 * Modèle de données représentant une vente complète enregistrée dans l'historique.
 */
public class VenteHistorique implements Serializable {

    private long id;
    private long timestampMs;
    private String nomClient;
    private double totalVente;
    private double montantRecu;
    private double monnaieRendue;
    private int nombreArticles;
    private List<LigneVenteHistorique> lignes;

    public VenteHistorique(long id, long timestampMs, String nomClient,
                           double totalVente, double montantRecu,
                           double monnaieRendue, int nombreArticles) {
        this.id = id;
        this.timestampMs = timestampMs;
        this.nomClient = nomClient;
        this.totalVente = totalVente;
        this.montantRecu = montantRecu;
        this.monnaieRendue = monnaieRendue;
        this.nombreArticles = nombreArticles;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public long getTimestampMs() { return timestampMs; }
    public void setTimestampMs(long t) { this.timestampMs = t; }
    public String getNomClient() { return nomClient; }
    public void setNomClient(String n) { this.nomClient = n; }
    public double getTotalVente() { return totalVente; }
    public void setTotalVente(double t) { this.totalVente = t; }
    public double getMontantRecu() { return montantRecu; }
    public void setMontantRecu(double m) { this.montantRecu = m; }
    public double getMonnaieRendue() { return monnaieRendue; }
    public void setMonnaieRendue(double m) { this.monnaieRendue = m; }
    public int getNombreArticles() { return nombreArticles; }
    public void setNombreArticles(int n) { this.nombreArticles = n; }
    public List<LigneVenteHistorique> getLignes() { return lignes; }
    public void setLignes(List<LigneVenteHistorique> l) { this.lignes = l; }
}
