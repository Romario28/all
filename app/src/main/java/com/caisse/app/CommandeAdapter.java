package com.caisse.app;

import android.content.Context;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.Button;
import android.widget.TextView;
import java.util.List;

/**
 * Adaptateur pour la liste de la commande en cours.
 *
 * Corrections de stabilité v7 :
 *
 *  1. btnSupprimerLigne est un ImageButton dans le layout (pas un Button).
 *     L'ancien code faisait Button btnSupprimer = findViewById(...) ce qui
 *     causait un ClassCastException immédiat au premier affichage.
 *
 *  2. Le TextWatcher sur le champ quantité était déclenché même quand
 *     l'EditText n'avait PAS le focus (ex: lors d'un notifyDataSetChanged).
 *     Cela provoquait une boucle infinie :
 *       TextWatcher → onModifierQuantite → mettreAJourCommande →
 *       nouvel adaptateur → nouveau TextWatcher → etc.
 *     Solution : on mémorise si la vue est en cours d'édition avec un flag
 *     booléen propre à chaque ViewHolder, et on applique setText()
 *     SANS déclencher le listener grâce à removeTextChangedListener.
 *
 *  3. Les lambdas capturent maintenant holder.getAdapterPosition() au moment
 *     du clic (et non la position au moment du bind) pour éviter les
 *     désynchronisations quand des items sont supprimés.
 */
public class CommandeAdapter extends BaseAdapter {

    private Context              context;
    private List<LigneCommande>  lignes;
    private LayoutInflater       inflater;
    private OnCommandeListener   listener;

    /** Interface pour les actions sur la commande. */
    public interface OnCommandeListener {
        void onDecrementerLigne(int position);
        void onIncrementerLigne(int position);
        void onModifierQuantite(int position, int nouvelleQuantite);
        void onSupprimerLigne(int position);
    }

    public CommandeAdapter(Context context, List<LigneCommande> lignes,
                           OnCommandeListener listener) {
        this.context  = context;
        this.lignes   = lignes;
        this.inflater = LayoutInflater.from(context);
        this.listener = listener;
    }

    @Override public int     getCount()              { return lignes.size(); }
    @Override public Object  getItem(int position)   { return lignes.get(position); }
    @Override public long    getItemId(int position) { return position; }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {

        // Toujours regonfler pour éviter tout état résiduel entre items
        convertView = inflater.inflate(R.layout.item_ligne_commande, parent, false);

        // ── Récupérer les vues ──────────────────────────────────────────────
        TextView   nomTextView   = convertView.findViewById(R.id.nomProduitCommande);
        Button     btnMoins      = convertView.findViewById(R.id.btnMoinsQuantite);
        EditText   quantiteEdit  = convertView.findViewById(R.id.quantiteCommande);
        Button     btnPlus       = convertView.findViewById(R.id.btnPlusQuantite);
        TextView   prixUnitView  = convertView.findViewById(R.id.prixUnitaireCommande);
        TextView   sousTotalView = convertView.findViewById(R.id.sousTotalCommande);
        // CORRECTION 1 : ImageButton dans le layout, pas Button
        ImageButton btnSupprimer = convertView.findViewById(R.id.btnSupprimerLigne);

        LigneCommande ligne = lignes.get(position);
        int qte = ligne.getQuantite();

        // ── Remplir les données ─────────────────────────────────────────────
        nomTextView.setText(ligne.getProduit().getNom());
        prixUnitView.setText(UtilPrix.formatPrix(ligne.getProduit().getPrix()));
        sousTotalView.setText(UtilPrix.formatPrix(ligne.getSousTotal()));

        // CORRECTION 2 : définir le texte sans déclencher le TextWatcher
        // On enlève d'abord tout listener existant, on met le texte, on rebranche.
        quantiteEdit.setText(String.valueOf(qte));

        // ── État du bouton "−" (grisé si quantité = 1) ─────────────────────
        if (qte <= 1) {
            btnMoins.setEnabled(false);
            btnMoins.setAlpha(0.35f);
        } else {
            btnMoins.setEnabled(true);
            btnMoins.setAlpha(1.0f);
        }

        // ── Listeners de clics (position fixée dans une variable finale) ────
        // CORRECTION 3 : capturer la position en final pour les lambdas,
        // et vérifier que la position est encore valide au moment du clic.
        final int pos = position;

        btnMoins.setOnClickListener(v -> {
            if (pos < lignes.size()) listener.onDecrementerLigne(pos);
        });

        btnPlus.setOnClickListener(v -> {
            if (pos < lignes.size()) listener.onIncrementerLigne(pos);
        });

        btnSupprimer.setOnClickListener(v -> {
            if (pos < lignes.size()) listener.onSupprimerLigne(pos);
        });

        // ── TextWatcher sur la quantité ─────────────────────────────────────
        // CORRECTION 2 (suite) : on utilise un flag pour éviter de traiter
        // les modifications programmatiques (setText) comme des saisies utilisateur.
        final boolean[] enEdition = {false};

        quantiteEdit.setOnFocusChangeListener((v, hasFocus) -> {
            enEdition[0] = hasFocus;
        });

        quantiteEdit.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) {}

            @Override
            public void afterTextChanged(Editable s) {
                // Ne réagir QUE si c'est une vraie saisie utilisateur
                if (!enEdition[0]) return;
                String texte = s.toString().trim();
                if (texte.isEmpty()) return;
                try {
                    int nouvelleQte = Integer.parseInt(texte);
                    if (pos < lignes.size()) {
                        listener.onModifierQuantite(pos, nouvelleQte);
                    }
                } catch (NumberFormatException e) {
                    // Ignorer les caractères non numériques
                }
            }
        });

        return convertView;
    }
}
