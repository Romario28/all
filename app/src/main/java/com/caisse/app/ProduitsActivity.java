package com.caisse.app;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import java.util.List;

public class ProduitsActivity extends AppCompatActivity {

    private EditText champNom, champPrix;
    private Button btnAjouter, btnTri;
    private ListView listeProduits;
    private TextView msgAucunProduit;
    private DatabaseHelper dbHelper;
    private List<Produit> produits;
    private ProduitListeAdapter listeAdapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_produits);
        dbHelper = new DatabaseHelper(this);
        champNom        = findViewById(R.id.champNomProduit);
        champPrix       = findViewById(R.id.champPrixProduit);
        btnAjouter      = findViewById(R.id.btnAjouterProduit);
        btnTri          = findViewById(R.id.btnTri);
        listeProduits   = findViewById(R.id.listeProduits);
        msgAucunProduit = findViewById(R.id.msgAucunProduit);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle("Gestion des produits");
        }
        btnAjouter.setOnClickListener(v -> ajouterProduit());
        btnTri.setOnClickListener(v -> afficherDialogueTri());
        mettreAJourLibelleTri();
        chargerProduits();
    }

    private void ajouterProduit() {
        String nom = champNom.getText().toString().trim();
        String prixStr = champPrix.getText().toString().trim();
        if (TextUtils.isEmpty(nom)) { champNom.setError("Obligatoire"); champNom.requestFocus(); return; }
        if (TextUtils.isEmpty(prixStr)) { champPrix.setError("Obligatoire"); champPrix.requestFocus(); return; }
        try {
            double prix = Double.parseDouble(prixStr);
            if (prix <= 0) { champPrix.setError("Prix > 0"); champPrix.requestFocus(); return; }
            long id = dbHelper.ajouterProduit(nom, prix);
            if (id != -1) {
                Toast.makeText(this, "Produit ajouté : " + nom, Toast.LENGTH_SHORT).show();
                champNom.setText(""); champPrix.setText(""); champNom.requestFocus();
                chargerProduits();
            }
        } catch (NumberFormatException e) { champPrix.setError("Prix invalide"); champPrix.requestFocus(); }
    }

    private void afficherDialogueTri() {
        final String[] options = {"🔤 Nom A → Z","🔤 Nom Z → A","💰 Prix croissant","💰 Prix décroissant"};
        final int[] cles = {TriProduits.TRI_NOM_ASC,TriProduits.TRI_NOM_DESC,TriProduits.TRI_PRIX_ASC,TriProduits.TRI_PRIX_DESC};
        int triActuel = TriProduits.getTriActuel(this);
        int sel = 0;
        for (int i = 0; i < cles.length; i++) if (cles[i] == triActuel) { sel = i; break; }
        final int[] choix = {sel};
        new AlertDialog.Builder(this).setTitle("Trier les produits par")
            .setSingleChoiceItems(options, sel, (d, w) -> choix[0] = w)
            .setPositiveButton("APPLIQUER", (d, w) -> {
                TriProduits.sauvegarderTri(this, cles[choix[0]]);
                mettreAJourLibelleTri(); chargerProduits();
                Toast.makeText(this, "Tri : " + options[choix[0]], Toast.LENGTH_SHORT).show();
            }).setNegativeButton("ANNULER", null).show();
    }

    private void mettreAJourLibelleTri() {
        int tri = TriProduits.getTriActuel(this);
        switch (tri) {
            case TriProduits.TRI_NOM_DESC:  btnTri.setText("🔤 Z → A"); break;
            case TriProduits.TRI_PRIX_ASC:  btnTri.setText("💰 Prix ↑"); break;
            case TriProduits.TRI_PRIX_DESC: btnTri.setText("💰 Prix ↓"); break;
            default:                        btnTri.setText("🔤 A → Z"); break;
        }
    }

    public void afficherDialogueModification(final Produit produit, final int position) {
        View vue = getLayoutInflater().inflate(R.layout.dialogue_modifier_produit, null);
        EditText editNom = vue.findViewById(R.id.editNomModif);
        EditText editPrix = vue.findViewById(R.id.editPrixModif);
        editNom.setText(produit.getNom());
        editPrix.setText(String.valueOf((int) produit.getPrix()));
        new AlertDialog.Builder(this).setTitle("Modifier le produit").setView(vue)
            .setPositiveButton("ENREGISTRER", (d, w) -> {
                String nvNom = editNom.getText().toString().trim();
                String nvPrixStr = editPrix.getText().toString().trim();
                if (TextUtils.isEmpty(nvNom) || TextUtils.isEmpty(nvPrixStr)) {
                    Toast.makeText(this, "Remplissez tous les champs", Toast.LENGTH_SHORT).show(); return;
                }
                try {
                    double nvPrix = Double.parseDouble(nvPrixStr);
                    if (nvPrix <= 0) { Toast.makeText(this, "Prix invalide", Toast.LENGTH_SHORT).show(); return; }
                    dbHelper.modifierProduit(produit.getId(), nvNom, nvPrix);
                    Toast.makeText(this, "Produit modifié", Toast.LENGTH_SHORT).show();
                    chargerProduits();
                } catch (NumberFormatException e) { Toast.makeText(this, "Prix invalide", Toast.LENGTH_SHORT).show(); }
            }).setNegativeButton("ANNULER", null).show();
    }

    public void confirmerSuppression(final Produit produit) {
        new AlertDialog.Builder(this).setTitle("Supprimer " + produit.getNom() + " ?")
            .setMessage("Action irréversible.")
            .setPositiveButton("SUPPRIMER", (d, w) -> {
                dbHelper.supprimerProduit(produit.getId());
                Toast.makeText(this, produit.getNom() + " supprimé", Toast.LENGTH_SHORT).show();
                chargerProduits();
            }).setNegativeButton("ANNULER", null).show();
    }

    private void chargerProduits() {
        produits = dbHelper.getTousProduits(TriProduits.getOrdreSQL(this));
        if (produits.isEmpty()) {
            msgAucunProduit.setVisibility(View.VISIBLE); listeProduits.setVisibility(View.GONE);
        } else {
            msgAucunProduit.setVisibility(View.GONE); listeProduits.setVisibility(View.VISIBLE);
            if (listeAdapter == null) { listeAdapter = new ProduitListeAdapter(this, produits); listeProduits.setAdapter(listeAdapter); }
            else listeAdapter.mettreAJourListe(produits);
        }
    }

    @Override public boolean onSupportNavigateUp() { onBackPressed(); return true; }
}
