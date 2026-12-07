package com.caisse.app;

import java.util.ArrayList;
import java.util.List;

/**
 * Représente un onglet de commande indépendant (une table / un client).
 * Chaque onglet possède :
 *   - un identifiant unique (persisté en SQLite)
 *   - un nom (ex: "Client 1", "Table 5", "Marie")
 *   - sa propre liste de lignes de commande, totalement indépendante des autres onglets
 *
 * Modification v4 :
 *   - Compteur statique d'articles libres pour garantir des IDs négatifs uniques.
 *     Les articles libres ont un ID ≤ -1000 pour ne jamais entrer en collision
 *     avec l'ID -1 utilisé par défaut dans le constructeur de Produit.
 *   - Méthode ajouterArticleLibre() dédiée : contrairement à ajouterProduit(),
 *     elle n'incrémente pas un article existant mais crée toujours une nouvelle ligne
 *     (deux articles libres de même nom sont indépendants).
 */
public class OngletCommande {

    // ── Compteur statique pour générer des IDs négatifs uniques aux articles libres ──
    // Commence à -1000 pour ne pas confondre avec l'ID -1 des Produit non persistés.
    // Décrémenté à chaque nouvel article libre créé (thread-safe inutile ici : UI thread only).
    private static long compteurArticlesLibres = -1000L;

    // Identifiant unique en base (−1 si pas encore persisté)
    private long id;

    // Nom affiché sur l'onglet
    private String nomClient;

    // Liste des articles de cet onglet (les plus récents en tête)
    private List<LigneCommande> lignes;

    public OngletCommande(long id, String nomClient) {
        this.id        = id;
        this.nomClient = nomClient;
        this.lignes    = new ArrayList<>();
    }

    // ── Getters / Setters ────────────────────────────────────────────────────

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public String getNomClient() { return nomClient; }
    public void setNomClient(String nomClient) { this.nomClient = nomClient; }

    public List<LigneCommande> getLignes() { return lignes; }
    public void setLignes(List<LigneCommande> lignes) { this.lignes = lignes; }

    // ── Méthodes de gestion de la commande ──────────────────────────────────

    /**
     * Ajouter un produit du catalogue à cet onglet.
     * Si le produit est déjà présent (même ID), incrémenter sa quantité
     * sans changer sa position. Sinon insérer en tête (plus récent en haut).
     *
     * @param produit Le produit du catalogue à ajouter
     */
    public void ajouterProduit(Produit produit) {
        for (LigneCommande ligne : lignes) {
            if (ligne.getProduit().getId() == produit.getId()) {
                ligne.incrementerQuantite();
                return;
            }
        }
        lignes.add(0, new LigneCommande(produit, 1));
    }

    /**
     * Ajouter un article libre (nom et prix saisis manuellement) à cet onglet.
     *
     * Contrairement à ajouterProduit(), cette méthode crée TOUJOURS une nouvelle
     * ligne indépendante, même si un article de même nom existe déjà.
     * Cela permet d'ajouter plusieurs "Service" à des prix différents par exemple.
     *
     * L'article reçoit un ID négatif unique (≤ -1000) pour :
     *   1. Signaler qu'il n'appartient pas au catalogue SQLite.
     *   2. Éviter toute collision avec des produits réels lors des comparaisons d'ID.
     *   3. Ne pas être sauvegardé dans la table produits.
     *
     * @param nom      Nom de l'article (ex: "Service", "Livraison"). "Article divers" si vide.
     * @param prix     Prix unitaire en Ariary (doit être > 0)
     * @param quantite Quantité initiale (≥ 1)
     */
    public void ajouterArticleLibre(String nom, double prix, int quantite) {
        // Attribuer un ID négatif unique pour cet article libre
        long idLibre = compteurArticlesLibres--;

        // Si le nom est vide, utiliser le nom par défaut
        String nomFinal = (nom == null || nom.trim().isEmpty()) ? "Article divers" : nom.trim();

        // Créer le produit temporaire (non persisté en base)
        Produit articleLibre = new Produit(idLibre, nomFinal, prix);

        // Insérer toujours en tête de liste (pas de fusion avec un article existant)
        lignes.add(0, new LigneCommande(articleLibre, quantite));
    }

    /**
     * Modifier la quantité d'une ligne. Supprime la ligne si quantité ≤ 0.
     *
     * @param index           Position de la ligne dans la liste
     * @param nouvelleQuantite Nouvelle quantité souhaitée
     */
    public void modifierQuantite(int index, int nouvelleQuantite) {
        if (index >= 0 && index < lignes.size()) {
            if (nouvelleQuantite <= 0) {
                lignes.remove(index);
            } else {
                lignes.get(index).setQuantite(nouvelleQuantite);
            }
        }
    }

    /**
     * Décrémenter la quantité d'une ligne de 1. Supprime si elle atteint 0.
     *
     * @param index Position de la ligne
     */
    public void decrementerQuantite(int index) {
        if (index >= 0 && index < lignes.size()) {
            int qte = lignes.get(index).getQuantite();
            if (qte <= 1) {
                lignes.remove(index);
            } else {
                lignes.get(index).setQuantite(qte - 1);
            }
        }
    }

    /**
     * Incrémenter la quantité d'une ligne de 1.
     *
     * @param index Position de la ligne
     */
    public void incrementerQuantite(int index) {
        if (index >= 0 && index < lignes.size()) {
            lignes.get(index).incrementerQuantite();
        }
    }

    /**
     * Supprimer une ligne de commande par son index.
     *
     * @param index Position de la ligne à supprimer
     */
    public void supprimerLigne(int index) {
        if (index >= 0 && index < lignes.size()) {
            lignes.remove(index);
        }
    }

    /**
     * Calculer le total de cet onglet en Ariary.
     * Inclut les articles libres comme les produits normaux.
     *
     * @return Montant total
     */
    public double getTotal() {
        double total = 0;
        for (LigneCommande ligne : lignes) {
            total += ligne.getSousTotal();
        }
        return total;
    }

    /**
     * Vérifier si cet onglet n'a aucun article.
     */
    public boolean estVide() {
        return lignes.isEmpty();
    }

    /**
     * Obtenir la quantité d'un produit du catalogue dans cet onglet.
     * Les articles libres (ID ≤ -1000) sont ignorés car ils ont des IDs uniques.
     * Retourne 0 si le produit n'est pas dans la commande.
     *
     * @param idProduit L'identifiant du produit catalogue à chercher
     * @return La quantité ou 0
     */
    public int getQuantiteProduit(long idProduit) {
        // Ne pas chercher les articles libres (leurs IDs sont ≤ -1000)
        if (idProduit <= -1000) return 0;
        for (LigneCommande ligne : lignes) {
            if (ligne.getProduit().getId() == idProduit) {
                return ligne.getQuantite();
            }
        }
        return 0;
    }

    /**
     * Vider complètement la commande de cet onglet.
     */
    public void vider() {
        lignes.clear();
    }
}
