package com.caisse.app;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.TextView;
import java.util.List;

/**
 * Adaptateur pour la grille des produits (GridView).
 *
 * Corrections de stabilité v7 :
 *
 *  1. Le Handler de surbrillance pouvait appeler notifyDataSetChanged()
 *     après que l'Activity soit détruite (rotation, retour arrière...).
 *     Solution : mémoriser le Runnable et l'annuler dans effacerSurbrillance().
 *
 *  2. Le ViewHolder était perdu si le fond de la vue était remplacé par
 *     setBackgroundResource() car cela détruit le tag. On déplace le fond
 *     sur la LinearLayout interne du FrameLayout (qui est le vrai bouton).
 *
 *  3. getTag() peut retourner null si une autre vue a réutilisé le convertView
 *     sans tag compatible. Ajout d'une vérification instanceof.
 */
public class ProduitGrilleAdapter extends BaseAdapter {

    private Context         context;
    private List<Produit>   produits;
    private LayoutInflater  inflater;
    private CommandeManager commandeManager;

    // Index du produit actuellement en surbrillance (-1 = aucun)
    private int     indexSurbrillance = -1;

    // Handler et Runnable mémorisés pour pouvoir annuler la surbrillance
    private final Handler  handlerSurbrillance = new Handler(Looper.getMainLooper());
    private Runnable       runnableEffacer     = null;

    public ProduitGrilleAdapter(Context context, List<Produit> produits) {
        this.context         = context;
        this.produits        = produits;
        this.inflater        = LayoutInflater.from(context);
        this.commandeManager = CommandeManager.getInstance();
    }

    @Override public int     getCount()              { return produits.size(); }
    @Override public Produit getItem(int position)   { return produits.get(position); }
    @Override public long    getItemId(int position) { return produits.get(position).getId(); }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        ViewHolder holder;

        if (convertView == null) {
            convertView = inflater.inflate(R.layout.item_produit_grille, parent, false);
            holder = new ViewHolder();
            holder.nomTextView   = convertView.findViewById(R.id.nomProduitGrille);
            holder.prixTextView  = convertView.findViewById(R.id.prixProduitGrille);
            holder.badgeTextView = convertView.findViewById(R.id.badgeQuantiteGrille);
            // CORRECTION 2 : stocker aussi la référence au LinearLayout interne
            // pour changer son fond sans effacer le tag du FrameLayout
            holder.fondBouton    = convertView.findViewById(R.id.fondBoutonProduit);
            convertView.setTag(holder);
        } else {
            Object tag = convertView.getTag();
            // CORRECTION 3 : vérifier que le tag est bien du bon type
            if (tag instanceof ViewHolder) {
                holder = (ViewHolder) tag;
            } else {
                // Tag incompatible : regonfler proprement
                convertView = inflater.inflate(R.layout.item_produit_grille, parent, false);
                holder = new ViewHolder();
                holder.nomTextView   = convertView.findViewById(R.id.nomProduitGrille);
                holder.prixTextView  = convertView.findViewById(R.id.prixProduitGrille);
                holder.badgeTextView = convertView.findViewById(R.id.badgeQuantiteGrille);
                holder.fondBouton    = convertView.findViewById(R.id.fondBoutonProduit);
                convertView.setTag(holder);
            }
        }

        Produit produit = produits.get(position);
        holder.nomTextView.setText(produit.getNom());
        holder.prixTextView.setText(UtilPrix.formatPrix(produit.getPrix()));

        // Badge quantité
        int qte = commandeManager.getQuantiteProduitActif(produit.getId());
        if (qte > 0) {
            holder.badgeTextView.setVisibility(View.VISIBLE);
            holder.badgeTextView.setText(String.valueOf(qte));
        } else {
            holder.badgeTextView.setVisibility(View.GONE);
        }

        // CORRECTION 2 : changer le fond sur la vue interne (pas le FrameLayout)
        // pour ne pas effacer le tag ViewHolder
        if (holder.fondBouton != null) {
            if (position == indexSurbrillance) {
                holder.fondBouton.setBackgroundResource(
                        R.drawable.fond_bouton_produit_surbrillance);
            } else {
                holder.fondBouton.setBackgroundResource(R.drawable.fond_bouton_produit);
            }
        }

        return convertView;
    }

    /** Mettre à jour la liste de produits et rafraîchir. */
    public void mettreAJourListe(List<Produit> nouveauxProduits) {
        this.produits = nouveauxProduits;
        notifyDataSetChanged();
    }

    /** Rafraîchir uniquement les badges. */
    public void rafraichirBadges() {
        notifyDataSetChanged();
    }

    /**
     * Mettre en surbrillance un produit 1 seconde puis revenir à la normale.
     * CORRECTION 1 : annuler le Runnable précédent avant d'en poster un nouveau.
     *
     * @param index Position du produit dans la grille
     */
    public void surlignerProduit(int index) {
        // Annuler un éventuel Runnable de surbrillance encore en attente
        if (runnableEffacer != null) {
            handlerSurbrillance.removeCallbacks(runnableEffacer);
        }

        indexSurbrillance = index;
        notifyDataSetChanged();

        // Programmer l'effacement après 1 seconde
        runnableEffacer = () -> {
            indexSurbrillance = -1;
            runnableEffacer = null;
            notifyDataSetChanged();
        };
        handlerSurbrillance.postDelayed(runnableEffacer, 1000);
    }

    /**
     * Effacer la surbrillance immédiatement et annuler le Runnable en attente.
     * CORRECTION 1 : empêche le crash si l'Activity est détruite.
     */
    public void effacerSurbrillance() {
        if (runnableEffacer != null) {
            handlerSurbrillance.removeCallbacks(runnableEffacer);
            runnableEffacer = null;
        }
        indexSurbrillance = -1;
        notifyDataSetChanged();
    }

    public List<Produit> getProduits() {
        return produits;
    }

    static class ViewHolder {
        TextView nomTextView;
        TextView prixTextView;
        TextView badgeTextView;
        View     fondBouton;     // LinearLayout interne dont on change le fond
    }
}
