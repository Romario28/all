package com.caisse.app;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.PopupMenu;
import android.widget.TextView;
import androidx.recyclerview.widget.RecyclerView;
import java.util.List;

/**
 * Adaptateur RecyclerView pour la barre d'onglets horizontale.
 *
 * Corrections de stabilité v7 :
 *
 *  1. Les lambdas des listeners utilisaient "position" (paramètre de
 *     onBindViewHolder), qui peut devenir invalide si des items sont
 *     insérés/supprimés après le bind. Remplacement par
 *     holder.getBindingAdapterPosition() au moment du clic, avec
 *     vérification que la valeur est valide (≠ RecyclerView.NO_ID).
 *
 *  2. PopupMenu peut crasher sur certains appareils si le contexte n'est
 *     pas une Activity. Ajout d'un try/catch défensif.
 *
 *  3. Import MenuItem inutilisé supprimé (provoquait un warning).
 */
public class OngletAdapter extends RecyclerView.Adapter<OngletAdapter.OngletViewHolder> {

    private Context                context;
    private List<OngletCommande>   onglets;
    private int                    indexActif;
    private OnOngletListener       listener;
    private LayoutInflater         inflater;

    public interface OnOngletListener {
        void onOngletSelectionne(int index);
        void onRenommerOnglet(int index);
        void onFermerOnglet(int index);
    }

    public OngletAdapter(Context context, List<OngletCommande> onglets,
                         int indexActif, OnOngletListener listener) {
        this.context    = context;
        this.onglets    = onglets;
        this.indexActif = indexActif;
        this.listener   = listener;
        this.inflater   = LayoutInflater.from(context);
    }

    @Override
    public OngletViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        View vue = inflater.inflate(R.layout.item_onglet, parent, false);
        return new OngletViewHolder(vue);
    }

    @Override
    public void onBindViewHolder(OngletViewHolder holder, int position) {
        OngletCommande onglet   = onglets.get(position);
        boolean        estActif = (position == indexActif);

        holder.nomTextView.setText(onglet.getNomClient());

        if (estActif) {
            holder.itemView.setBackgroundResource(R.drawable.fond_onglet_actif);
            holder.nomTextView.setTextColor(
                    context.getResources().getColor(android.R.color.white));
            holder.btnMenu.setImageResource(R.drawable.more_vert_40px);
        } else {
            holder.itemView.setBackgroundResource(R.drawable.fond_onglet_inactif);
            holder.nomTextView.setTextColor(
                    context.getResources().getColor(R.color.texte_normal));
            holder.btnMenu.setImageResource(R.drawable.more_vert_40px_orange);
        }

        // CORRECTION 1 : résoudre la position DYNAMIQUEMENT au moment du clic
        holder.itemView.setOnClickListener(v -> {
            int pos = holder.getBindingAdapterPosition();
            if (pos != RecyclerView.NO_ID && listener != null) {
                listener.onOngletSelectionne(pos);
            }
        });

        holder.itemView.setOnLongClickListener(v -> {
            int pos = holder.getBindingAdapterPosition();
            if (pos != RecyclerView.NO_ID && listener != null) {
                listener.onRenommerOnglet(pos);
            }
            return true;
        });

        holder.btnMenu.setOnClickListener(v -> {
            int pos = holder.getBindingAdapterPosition();
            if (pos != RecyclerView.NO_ID) {
                afficherMenuContextuel(v, pos);
            }
        });
    }

    /**
     * Afficher le PopupMenu contextuel (Renommer / Fermer).
     * CORRECTION 2 : try/catch pour éviter les crashes sur certains appareils.
     */
    private void afficherMenuContextuel(View ancre, int position) {
        try {
            PopupMenu menu = new PopupMenu(context, ancre);
            menu.getMenu().add(0, 1, 0, "✏ Renommer");
            menu.getMenu().add(0, 2, 1, "✕ Fermer");

            menu.setOnMenuItemClickListener(item -> {
                // Revérifier la position au moment de la sélection
                if (position >= onglets.size()) return false;
                if (item.getItemId() == 1) {
                    if (listener != null) listener.onRenommerOnglet(position);
                    return true;
                } else if (item.getItemId() == 2) {
                    if (listener != null) listener.onFermerOnglet(position);
                    return true;
                }
                return false;
            });

            menu.show();
        } catch (Exception e) {
            // Sécurité : si le PopupMenu ne peut pas s'afficher (contexte invalide,
            // window détachée…), on ignore silencieusement plutôt que de crasher.
        }
    }

    @Override
    public int getItemCount() {
        return onglets.size();
    }

    public void setIndexActif(int index) {
        int ancien   = this.indexActif;
        this.indexActif = index;
        notifyItemChanged(ancien);
        notifyItemChanged(index);
    }

    public void mettreAJour(List<OngletCommande> nouveauxOnglets, int nouvelIndex) {
        this.onglets    = nouveauxOnglets;
        this.indexActif = nouvelIndex;
        notifyDataSetChanged();
    }

    static class OngletViewHolder extends RecyclerView.ViewHolder {
        TextView    nomTextView;
        ImageButton btnMenu;

        OngletViewHolder(View itemView) {
            super(itemView);
            nomTextView = itemView.findViewById(R.id.nomOnglet);
            btnMenu     = itemView.findViewById(R.id.btnMenuOnglet);
        }
    }
}
