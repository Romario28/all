package com.caisse.app;

import java.io.Serializable;

/**
 * Modèle de données pour un produit.
 * Contient l'identifiant, le nom et le prix unitaire en Ariary.
 */
public class Produit implements Serializable {

    private long id;
    private String nom;
    private double prix;

    public Produit(long id, String nom, double prix) {
        this.id = id;
        this.nom = nom;
        this.prix = prix;
    }

    public Produit(String nom, double prix) {
        this.id = -1;
        this.nom = nom;
        this.prix = prix;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }

    public double getPrix() { return prix; }
    public void setPrix(double prix) { this.prix = prix; }

    @Override
    public String toString() {
        return nom + " - " + UtilPrix.formatPrix(prix);
    }
}
