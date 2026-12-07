package com.caisse.app;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import java.util.List;

/**
 * Écran de paiement pour l'onglet actif — v5.
 *
 * Modifications :
 *   - Bouton "Annuler" (btnAnnulerPaiement) avec icône remove_done_40px :
 *     retour simple à l'écran principal sans enregistrer la vente.
 *   - Bouton "Valider" (btnNouvelleVente) avec icône done_all_40px :
 *     enregistre la vente, ferme l'onglet, retourne à MainActivity.
 *   - Le champ nom est pré-rempli avec le nom de l'onglet actif.
 */
public class PaiementActivity extends AppCompatActivity {

    private TextView totalAPayerTextView;
    private EditText champNomClient;
    private EditText champMontantRecu;
    private TextView monnaieTextView;
    private Button   btnNouvelleVente;      // Bouton Valider (done_all)
    private Button   btnAnnulerPaiement;    // Bouton Annuler (remove_done)

    private DatabaseHelper  dbHelper;
    private CommandeManager commandeManager;
    private double          totalCommande;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_paiement);

        // Masquer la ActionBar système (on utilise notre propre layout)
        if (getSupportActionBar() != null) getSupportActionBar().hide();

        dbHelper        = new DatabaseHelper(this);
        commandeManager = CommandeManager.getInstance();
        totalCommande   = commandeManager.getTotal();

        // Récupérer les vues
        totalAPayerTextView = findViewById(R.id.totalAPayer);
        champNomClient      = findViewById(R.id.champNomClient);
        champMontantRecu    = findViewById(R.id.champMontantRecu);
        monnaieTextView     = findViewById(R.id.monnaieARendre);
        btnNouvelleVente    = findViewById(R.id.btnNouvelleVente);
        btnAnnulerPaiement  = findViewById(R.id.btnAnnulerPaiement);

        // Afficher le total en Ariary
        totalAPayerTextView.setText(UtilPrix.formatPrix(totalCommande));

        // Pré-remplir le nom du client avec le nom de l'onglet actif
        OngletCommande ongletActif = commandeManager.getOngletActif();
        if (ongletActif != null) {
            champNomClient.setText(ongletActif.getNomClient());
        } else {
            // Fallback : générer un numéro automatique
            int prochainNumero = dbHelper.getNombreVentes() + 1;
            champNomClient.setHint("Client N°" + prochainNumero);
        }

        // Calcul de la monnaie à rendre en temps réel à chaque frappe
        champMontantRecu.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) {}
            @Override
            public void afterTextChanged(Editable s) {
                calculerMonnaie(s.toString());
            }
        });

        // Bouton Valider → enregistrer et retourner
        btnNouvelleVente.setOnClickListener(v -> validerEtEnregistrerVente());

        // Bouton Annuler → retour simple sans enregistrer
        btnAnnulerPaiement.setOnClickListener(v -> {
            // Retourner simplement à l'écran précédent sans rien enregistrer
            finish();
        });
    }

    /**
     * Valider le paiement :
     *   1. Vérifier que le montant reçu est suffisant (si renseigné).
     *   2. Déterminer le nom du client (saisi ou généré automatiquement).
     *   3. Enregistrer la vente dans l'historique SQLite.
     *   4. Supprimer l'onglet actif de SQLite et du CommandeManager.
     *   5. Retourner à MainActivity.
     */
    private void validerEtEnregistrerVente() {
        String montantStr  = champMontantRecu.getText().toString().trim();
        double montantRecu = 0;

        // Vérifier le montant saisi (si présent)
        if (!montantStr.isEmpty()) {
            try {
                montantRecu = Double.parseDouble(montantStr);
                if (montantRecu < totalCommande) {
                    Toast.makeText(this, "Montant insuffisant !", Toast.LENGTH_SHORT).show();
                    return;
                }
            } catch (NumberFormatException e) {
                Toast.makeText(this, "Montant invalide", Toast.LENGTH_SHORT).show();
                return;
            }
        }

        // Déterminer le nom du client
        String nomClient = champNomClient.getText().toString().trim();
        if (nomClient.isEmpty()) {
            int prochainNumero = dbHelper.getNombreVentes() + 1;
            nomClient = "Client N°" + prochainNumero;
        }

        // Calculer la monnaie rendue
        double monnaieRendue = (montantRecu > 0) ? (montantRecu - totalCommande) : 0;

        // Enregistrer la vente dans l'historique SQLite (transaction atomique)
        List<LigneCommande> lignes = commandeManager.getLignes();
        dbHelper.enregistrerVente(nomClient, totalCommande, montantRecu, monnaieRendue, lignes);

        // Supprimer l'onglet actif de SQLite (ON DELETE CASCADE supprime ses lignes)
        OngletCommande ongletActif = commandeManager.getOngletActif();
        if (ongletActif != null && ongletActif.getId() >= 0) {
            dbHelper.supprimerOnglet(ongletActif.getId());
        }

        // Fermer l'onglet dans le CommandeManager (recréé "Client 1" si c'était le dernier)
        commandeManager.fermerOngletActif();

        // Si un onglet "Client 1" a été recréé automatiquement, le persister en SQLite
        OngletCommande nouvelActif = commandeManager.getOngletActif();
        if (nouvelActif != null && nouvelActif.getId() < 0) {
            long newId = dbHelper.sauvegarderOnglet(nouvelActif, 0);
            nouvelActif.setId(newId);
        }

        // Retourner à l'écran principal (FLAG_ACTIVITY_CLEAR_TOP évite les doublons de pile)
        Intent intent = new Intent(this, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
        startActivity(intent);
        finish();

        Toast.makeText(this, "Vente enregistrée !", Toast.LENGTH_SHORT).show();
    }

    /**
     * Calculer et afficher la monnaie à rendre en temps réel.
     * Affichage en vert si OK, rouge si montant insuffisant.
     *
     * @param montantStr Le texte saisi dans le champ montant reçu
     */
    private void calculerMonnaie(String montantStr) {
        if (montantStr.isEmpty()) {
            monnaieTextView.setText("—");
            monnaieTextView.setTextColor(getResources().getColor(R.color.texte_normal));
            return;
        }
        try {
            double montantRecu = Double.parseDouble(montantStr);
            double monnaie     = montantRecu - totalCommande;

            if (monnaie < 0) {
                // Montant insuffisant : afficher en rouge le manque
                monnaieTextView.setText(UtilPrix.formatManque(Math.abs(monnaie)));
                monnaieTextView.setTextColor(getResources().getColor(R.color.rouge));
            } else if (monnaie == 0) {
                // Compte juste
                monnaieTextView.setText("Compte juste ✓");
                monnaieTextView.setTextColor(getResources().getColor(R.color.vert));
            } else {
                // Monnaie à rendre en vert
                monnaieTextView.setText(UtilPrix.formatPrix(monnaie));
                monnaieTextView.setTextColor(getResources().getColor(R.color.vert));
            }
        } catch (NumberFormatException e) {
            monnaieTextView.setText("—");
        }
    }
}
