package com.caisse.app;

/**
 * Représente une ligne dans une commande en cours.
 * Associe un produit à une quantité commandée.
 */
public class LigneCommande {

    private Produit produit;
    private int quantite;

    public LigneCommande(Produit produit, int quantite) {
        this.produit = produit;
        this.quantite = quantite;
    }

    public Produit getProduit() { return produit; }
    public void setProduit(Produit produit) { this.produit = produit; }

    public int getQuantite() { return quantite; }
    public void setQuantite(int quantite) { this.quantite = quantite; }

    /** Calculer le sous-total pour cette ligne (prix × quantité). */
    public double getSousTotal() {
        return produit.getPrix() * quantite;
    }

    /** Incrémenter la quantité de 1. */
    public void incrementerQuantite() {
        this.quantite++;
    }
}
