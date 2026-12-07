package com.caisse.app;

import java.util.ArrayList;
import java.util.List;

/**
 * Gestionnaire singleton des commandes multi-onglets.
 * Maintient la liste de tous les onglets ouverts et l'onglet actif.
 *
 * Chaque onglet est une instance indépendante d'OngletCommande.
 * L'onglet actif est celui sur lequel portent toutes les opérations
 * (ajout produit, calcul total, encaissement).
 *
 * La persistance SQLite est gérée par DatabaseHelper ; ce singleton
 * est uniquement la vue en mémoire de l'état courant.
 */
public class CommandeManager {

    // Instance unique (singleton)
    private static CommandeManager instance;

    // Liste de tous les onglets ouverts
    private List<OngletCommande> onglets;

    // Index de l'onglet actuellement actif
    private int indexActif;

    // Compteur pour auto-nommer les nouveaux onglets ("Client 1", "Client 2", ...)
    private int compteurClient;

    private CommandeManager() {
        onglets = new ArrayList<>();
        indexActif = 0;
        compteurClient = 1;
    }

    /** Obtenir l'instance unique du gestionnaire. */
    public static CommandeManager getInstance() {
        if (instance == null) {
            instance = new CommandeManager();
        }
        return instance;
    }

    /**
     * Réinitialiser complètement le singleton (appelé au redémarrage de l'app
     * après chargement des onglets depuis SQLite).
     */
    public static void reinitialiser() {
        instance = new CommandeManager();
    }

    // ── Gestion des onglets ──────────────────────────────────────────────────

    /**
     * Ajouter un onglet déjà construit (utilisé lors du chargement SQLite).
     * @param onglet L'onglet à ajouter
     */
    public void ajouterOnglet(OngletCommande onglet) {
        onglets.add(onglet);
        // Maintenir le compteur au-dessus du plus grand numéro existant
        String nom = onglet.getNomClient();
        if (nom.startsWith("Client ")) {
            try {
                int numero = Integer.parseInt(nom.substring(7).trim());
                if (numero >= compteurClient) {
                    compteurClient = numero + 1;
                }
            } catch (NumberFormatException e) {
                // Nom personnalisé, pas de numéro
            }
        }
    }

    /**
     * Créer un nouvel onglet nommé automatiquement "Client X" et l'activer.
     * @return Le nouvel onglet créé (id = -1, à persister par l'appelant)
     */
    public OngletCommande creerNouvelOnglet() {
        String nom = "Client " + compteurClient;
        compteurClient++;
        OngletCommande nouvel = new OngletCommande(-1, nom);
        onglets.add(nouvel);
        indexActif = onglets.size() - 1;
        return nouvel;
    }

    /**
     * Fermer (supprimer) un onglet par son index.
     * Si c'était le dernier onglet, recréer automatiquement "Client 1".
     * Ajuste l'index actif pour ne pas dépasser les bornes.
     *
     * @param index L'index de l'onglet à fermer
     */
    public void fermerOnglet(int index) {
        if (index >= 0 && index < onglets.size()) {
            onglets.remove(index);
        }

        // S'il ne reste plus aucun onglet, recréer "Client 1"
        if (onglets.isEmpty()) {
            compteurClient = 1;
            creerNouvelOnglet();
            return;
        }

        // Ajuster l'index actif pour qu'il reste valide
        if (indexActif >= onglets.size()) {
            indexActif = onglets.size() - 1;
        }
    }

    /**
     * Fermer l'onglet actif après paiement (l'onglet est supprimé).
     * Même comportement que fermerOnglet(indexActif).
     */
    public void fermerOngletActif() {
        fermerOnglet(indexActif);
    }

    // ── Accès à l'onglet actif ───────────────────────────────────────────────

    /**
     * Obtenir l'onglet actuellement actif.
     * @return L'onglet actif, ou null si la liste est vide (ne devrait pas arriver)
     */
    public OngletCommande getOngletActif() {
        if (onglets.isEmpty()) return null;
        return onglets.get(indexActif);
    }

    /**
     * Changer l'onglet actif.
     * @param index Le nouvel index actif
     */
    public void setIndexActif(int index) {
        if (index >= 0 && index < onglets.size()) {
            indexActif = index;
        }
    }

    public int getIndexActif() {
        return indexActif;
    }

    public List<OngletCommande> getOnglets() {
        return onglets;
    }

    public int getNombreOnglets() {
        return onglets.size();
    }

    // ── Délégation vers l'onglet actif (API compatible avec l'ancien code) ───

    /**
     * Ajouter un produit à l'onglet actif.
     */
    public void ajouterProduit(Produit produit) {
        OngletCommande actif = getOngletActif();
        if (actif != null) actif.ajouterProduit(produit);
    }

    /**
     * Modifier la quantité d'une ligne dans l'onglet actif.
     */
    public void modifierQuantite(int index, int nouvelleQuantite) {
        OngletCommande actif = getOngletActif();
        if (actif != null) actif.modifierQuantite(index, nouvelleQuantite);
    }

    /**
     * Décrémenter la quantité d'une ligne dans l'onglet actif.
     */
    public void decrementerQuantite(int index) {
        OngletCommande actif = getOngletActif();
        if (actif != null) actif.decrementerQuantite(index);
    }

    /**
     * Incrémenter la quantité d'une ligne dans l'onglet actif.
     */
    public void incrementerQuantite(int index) {
        OngletCommande actif = getOngletActif();
        if (actif != null) actif.incrementerQuantite(index);
    }

    /**
     * Supprimer une ligne dans l'onglet actif.
     */
    public void supprimerLigne(int index) {
        OngletCommande actif = getOngletActif();
        if (actif != null) actif.supprimerLigne(index);
    }

    /**
     * Obtenir le total de l'onglet actif.
     */
    public double getTotal() {
        OngletCommande actif = getOngletActif();
        return actif != null ? actif.getTotal() : 0;
    }

    /**
     * Obtenir les lignes de l'onglet actif.
     */
    public List<LigneCommande> getLignes() {
        OngletCommande actif = getOngletActif();
        return actif != null ? actif.getLignes() : new ArrayList<>();
    }

    /**
     * Vider la commande de l'onglet actif.
     */
    public void viderCommande() {
        OngletCommande actif = getOngletActif();
        if (actif != null) actif.vider();
    }

    /**
     * Vérifier si l'onglet actif est vide.
     */
    public boolean estVide() {
        OngletCommande actif = getOngletActif();
        return actif == null || actif.estVide();
    }

    /**
     * Obtenir la quantité d'un produit dans l'onglet actif (pour les badges).
     */
    public int getQuantiteProduitActif(long idProduit) {
        OngletCommande actif = getOngletActif();
        return actif != null ? actif.getQuantiteProduit(idProduit) : 0;
    }

    public int getCompteurClient() { return compteurClient; }
    public void setCompteurClient(int c) { this.compteurClient = c; }
}
