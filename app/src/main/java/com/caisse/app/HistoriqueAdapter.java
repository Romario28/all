package com.caisse.app;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Adaptateur pour l'écran historique des ventes — v5.
 *
 * Modification :
 *   - L'indicateur expand ▼/▲ est maintenant un ImageView (R.id.indicateurExpand).
 *   - Fermé  → src = keyboard_arrow_down_40px_orange
 *   - Ouvert → src = keyboard_arrow_up_40px_orange
 */
public class HistoriqueAdapter extends BaseAdapter {

    private Context context;
    private List<VenteHistorique> ventes;
    private DatabaseHelper dbHelper;
    private LayoutInflater inflater;

    // Positions actuellement développées
    private Set<Integer> positionsExpandees;

    // Format de date : jj/mm/aaaa hh:mm
    private static final SimpleDateFormat FORMAT_DATE =
        new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE);

    public HistoriqueAdapter(Context context, List<VenteHistorique> ventes,
                             DatabaseHelper dbHelper) {
        this.context            = context;
        this.ventes             = ventes;
        this.dbHelper           = dbHelper;
        this.inflater           = LayoutInflater.from(context);
        this.positionsExpandees = new HashSet<>();
    }

    @Override
    public int getCount() { return ventes.size(); }

    @Override
    public VenteHistorique getItem(int position) { return ventes.get(position); }

    @Override
    public long getItemId(int position) { return ventes.get(position).getId(); }

    @Override
    public View getView(final int position, View convertView, ViewGroup parent) {
        convertView = inflater.inflate(R.layout.item_vente_historique, parent, false);

        TextView   dateView     = convertView.findViewById(R.id.venteDate);
        TextView   clientView   = convertView.findViewById(R.id.venteNomClient);
        TextView   totalView    = convertView.findViewById(R.id.venteTotal);
        TextView   nbView       = convertView.findViewById(R.id.venteNbArticles);
        TextView   recuView     = convertView.findViewById(R.id.venteMontantRecu);
        TextView   monnaieView  = convertView.findViewById(R.id.venteMonnaie);
        // ImageView pour l'indicateur expand (v5 : plus de TextView ▼/▲)
        ImageView  expandIcon   = convertView.findViewById(R.id.indicateurExpand);
        LinearLayout zoneDetail = convertView.findViewById(R.id.zoneDetailVente);

        VenteHistorique vente = ventes.get(position);

        // Remplir les données
        dateView.setText(FORMAT_DATE.format(new Date(vente.getTimestampMs())));
        clientView.setText(vente.getNomClient());
        totalView.setText(UtilPrix.formatPrix(vente.getTotalVente()));

        int nb = vente.getNombreArticles();
        nbView.setText(nb + " article" + (nb > 1 ? "s" : ""));

        if (vente.getMontantRecu() > 0) {
            recuView.setText("Reçu : " + UtilPrix.formatPrix(vente.getMontantRecu()));
            monnaieView.setText("Rendu : " + UtilPrix.formatPrix(vente.getMonnaieRendue()));
            recuView.setVisibility(View.VISIBLE);
            monnaieView.setVisibility(View.VISIBLE);
        } else {
            recuView.setVisibility(View.GONE);
            monnaieView.setVisibility(View.GONE);
        }

        // Gérer l'expansion
        boolean estExpande = positionsExpandees.contains(position);
        if (estExpande) {
            // Icône flèche HAUT (ouvert)
            expandIcon.setImageResource(R.drawable.keyboard_arrow_up_40px_orange);
            zoneDetail.setVisibility(View.VISIBLE);

            // Charger les lignes si nécessaire
            if (vente.getLignes() == null) {
                vente.setLignes(dbHelper.getLignesVente(vente.getId()));
            }
            // Remplir le détail
            zoneDetail.removeAllViews();
            for (LigneVenteHistorique ligne : vente.getLignes()) {
                View vueLigne = inflater.inflate(R.layout.item_detail_vente, zoneDetail, false);
                ((TextView) vueLigne.findViewById(R.id.detailNomProduit))
                        .setText(ligne.getNomProduit());
                ((TextView) vueLigne.findViewById(R.id.detailPrixQte))
                        .setText(UtilPrix.formatPrix(ligne.getPrixUnitaire())
                                + " × " + ligne.getQuantite());
                ((TextView) vueLigne.findViewById(R.id.detailSousTotal))
                        .setText(UtilPrix.formatPrix(ligne.getSousTotal()));
                zoneDetail.addView(vueLigne);
            }
        } else {
            // Icône flèche BAS (fermé)
            expandIcon.setImageResource(R.drawable.keyboard_arrow_down_40px_orange);
            zoneDetail.setVisibility(View.GONE);
        }

        // Basculer l'état au clic
        convertView.setOnClickListener(v -> {
            if (positionsExpandees.contains(position)) {
                positionsExpandees.remove(position);
            } else {
                positionsExpandees.add(position);
            }
            notifyDataSetChanged();
        });

        return convertView;
    }

    /** Mettre à jour la liste et réinitialiser les expansions. */
    public void mettreAJourListe(List<VenteHistorique> nouvellesVentes) {
        this.ventes = nouvellesVentes;
        positionsExpandees.clear();
        notifyDataSetChanged();
    }
}
