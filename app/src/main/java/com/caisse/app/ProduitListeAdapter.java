package com.caisse.app;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageButton;
import android.widget.TextView;
import java.util.List;

/**
 * Adaptateur pour la liste des produits dans l'écran Paramètres.
 *
 * Correction v7 :
 *   Le layout item_produit_liste.xml utilise des ImageButton (edit_40px et
 *   delete_forever_40px) depuis la migration vers les icônes Material.
 *   L'ancien code déclarait Button btnMod, btnSup dans le ViewHolder, ce qui
 *   provoquait un ClassCastException immédiat au premier affichage de la liste.
 *   Correction : tous les boutons sont maintenant déclarés en ImageButton.
 */
public class ProduitListeAdapter extends BaseAdapter {

    private ProduitsActivity activity;
    private List<Produit>    produits;
    private LayoutInflater   inflater;

    public ProduitListeAdapter(ProduitsActivity activity, List<Produit> produits) {
        this.activity = activity;
        this.produits = produits;
        this.inflater = LayoutInflater.from(activity);
    }

    @Override public int     getCount()              { return produits.size(); }
    @Override public Produit getItem(int position)   { return produits.get(position); }
    @Override public long    getItemId(int position) { return produits.get(position).getId(); }

    @Override
    public View getView(final int position, View convertView, ViewGroup parent) {
        ViewHolder holder;

        if (convertView == null) {
            convertView = inflater.inflate(R.layout.item_produit_liste, parent, false);
            holder = new ViewHolder();
            holder.nomTextView  = convertView.findViewById(R.id.nomProduitListe);
            holder.prixTextView = convertView.findViewById(R.id.prixProduitListe);
            // CORRECTION : ImageButton et non Button (layout utilise des icônes Material)
            holder.btnModifier  = convertView.findViewById(R.id.btnModifierProduit);
            holder.btnSupprimer = convertView.findViewById(R.id.btnSupprimerProduit);
            convertView.setTag(holder);
        } else {
            Object tag = convertView.getTag();
            if (tag instanceof ViewHolder) {
                holder = (ViewHolder) tag;
            } else {
                // Tag incompatible : regonfler proprement
                convertView = inflater.inflate(R.layout.item_produit_liste, parent, false);
                holder = new ViewHolder();
                holder.nomTextView  = convertView.findViewById(R.id.nomProduitListe);
                holder.prixTextView = convertView.findViewById(R.id.prixProduitListe);
                holder.btnModifier  = convertView.findViewById(R.id.btnModifierProduit);
                holder.btnSupprimer = convertView.findViewById(R.id.btnSupprimerProduit);
                convertView.setTag(holder);
            }
        }

        final Produit produit = produits.get(position);
        holder.nomTextView.setText(produit.getNom());
        holder.prixTextView.setText(UtilPrix.formatPrix(produit.getPrix()));

        // Capturer la position en final pour les lambdas
        final int pos = position;

        holder.btnModifier.setOnClickListener(v -> {
            if (pos < produits.size()) {
                activity.afficherDialogueModification(produits.get(pos), pos);
            }
        });

        holder.btnSupprimer.setOnClickListener(v -> {
            if (pos < produits.size()) {
                activity.confirmerSuppression(produits.get(pos));
            }
        });

        return convertView;
    }

    /** Mettre à jour la liste et rafraîchir l'affichage. */
    public void mettreAJourListe(List<Produit> nouveauxProduits) {
        this.produits = nouveauxProduits;
        notifyDataSetChanged();
    }

    /** ViewHolder avec ImageButton (correspondant au layout item_produit_liste.xml). */
    static class ViewHolder {
        TextView    nomTextView;
        TextView    prixTextView;
        ImageButton btnModifier;   // edit_40px
        ImageButton btnSupprimer;  // delete_forever_40px
    }
}
