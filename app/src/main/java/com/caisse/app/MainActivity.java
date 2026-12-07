package com.caisse.app;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.ViewSwitcher;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import java.text.Normalizer;
import java.util.List;

/**
 * Écran principal de vente — v8.
 *
 * Modification 5 : séparateur draggable entre la grille produits et la zone commande.
 *
 * Principe de fonctionnement du séparateur :
 *
 *   1. Au premier affichage (GlobalLayoutListener), on mesure la hauteur totale
 *      disponible dans zonePrincipale, puis on applique les hauteurs initiales
 *      (60% grille / 40% commande, ou la valeur sauvegardée en SharedPreferences).
 *
 *   2. OnTouchListener sur separateurDrag :
 *      - ACTION_DOWN  : mémoriser la position Y du doigt + la hauteur courante
 *                       de la grille. Afficher la pill (capsule animée).
 *      - ACTION_MOVE  : delta Y = position actuelle − position initiale.
 *                       Nouvelle hauteur grille = hauteur initiale + delta.
 *                       Clamp entre MIN_HAUTEUR_DP et 70% de la zone totale.
 *                       Appliquer immédiatement via setLayoutParams.
 *      - ACTION_UP    : sauvegarder la position en SharedPreferences.
 *                       Masquer la pill après DELAI_MASQUAGE_PILL ms.
 *
 *   3. La pill (View pillSeparateur) est animée en alpha :
 *      - alpha 0 → 1 en 100ms au toucher (état actif : drawable bleu).
 *      - alpha 1 → 0 en 300ms après relâchement (avec délai de 1500ms).
 */
public class MainActivity extends AppCompatActivity {

    // ── Constantes du séparateur ──────────────────────────────────────────────

    /** Clé SharedPreferences pour la position du séparateur (hauteur grille en px). */
    private static final String PREFS_NOM           = "caisse_prefs";
    private static final String PREFS_HAUTEUR_GRILLE = "separateur_hauteur_grille_px";

    /** Hauteur minimale de chaque zone en dp. */
    private static final int MIN_HAUTEUR_DP = 80;

    /** Pourcentage maximum qu'une zone peut occuper (70%). */
    private static final float MAX_RATIO = 0.70f;

    /** Délai en ms avant de masquer la pill après le relâchement. */
    private static final long DELAI_MASQUAGE_PILL = 1500;

    // ── Composants de l'interface ─────────────────────────────────────────────

    // En-tête
    private ViewSwitcher switcherTitreRecherche;
    private ImageButton  btnToggleRecherche;
    private ImageButton  btnHistorique;
    private ImageButton  btnParametres;
    private EditText     champRecherche;
    private ImageButton  btnEffacerRecherche;
    private TextView     msgRechercheVide;

    // Onglets
    private RecyclerView barreOnglets;
    private Button       btnNouvelOnglet;

    // Zone principale redimensionnable
    private LinearLayout zonePrincipale;   // conteneur parent des deux zones + séparateur
    private GridView     grilleProduitsView;
    private FrameLayout  separateurDrag;   // zone tactile du séparateur (18dp)
    private View         pillSeparateur;   // capsule visible au centre du séparateur
    private LinearLayout zoneCommande;     // panneau commande en cours

    // Commande
    private TextView     titreCommande;
    private Button       btnArticleLibre;
    private TextView     msgCommandeVide;
    private ListView     listeCommandeView;

    // Pied de page
    private TextView     totalTextView;
    private Button       btnVider;
    private Button       btnEncaisser;

    // ── Données et adaptateurs ────────────────────────────────────────────────
    private DatabaseHelper       dbHelper;
    private CommandeManager      commandeManager;
    private OngletAdapter        ongletAdapter;
    private ProduitGrilleAdapter grilleAdapter;
    private CommandeAdapter      commandeAdapter;
    private List<Produit>        listeProduits;

    // ── État du séparateur ────────────────────────────────────────────────────

    /** Hauteur totale disponible dans zonePrincipale (calculée après le layout). */
    private int hauteurTotaleDisponible = 0;

    /** Hauteur courante de la grille en pixels (modifiée par le drag). */
    private int hauteurGrillePx = 0;

    /** Position Y du doigt au moment de l'ACTION_DOWN (en px relatif à l'écran). */
    private float touchYInitial = 0f;

    /** Hauteur de la grille au moment de l'ACTION_DOWN (avant le drag). */
    private int hauteurGrilleAuDown = 0;

    /** Hauteur du séparateur en pixels (calculée une fois depuis les dp). */
    private int hauteurSeparateurPx = 0;

    /** Handler pour programmer le masquage différé de la pill. */
    private final Handler handlerPill = new Handler(Looper.getMainLooper());

    /** Runnable de masquage de la pill (mémorisé pour pouvoir l'annuler). */
    private Runnable runnableMasquerPill = null;

    // ── État de la recherche ──────────────────────────────────────────────────
    private boolean rechercheActive = false;

    // ── Layout manager ────────────────────────────────────────────────────────
    private LinearLayoutManager ongletLayoutManager;

    // ═════════════════════════════════════════════════════════════════════════
    // CYCLE DE VIE
    // ═════════════════════════════════════════════════════════════════════════

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        if (getSupportActionBar() != null) getSupportActionBar().hide();

        dbHelper = new DatabaseHelper(this);
        initialiserComposants();
        chargerOuInitialiserOnglets();
        initialiserAdaptateurCommande();
        configurerBarreOnglets();
        configurerRecherche();
        configurerBoutons();

        // Initialiser le séparateur une fois que le layout est mesuré
        configurerSeparateur();

        if (dbHelper.getNombreProduits() == 0) {
            Toast.makeText(this,
                "Bienvenue ! Commencez par ajouter vos produits.",
                Toast.LENGTH_LONG).show();
            startActivity(new Intent(this, ProduitsActivity.class));
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        chargerProduits();
        if (commandeAdapter != null) commandeAdapter.notifyDataSetChanged();
        rafraichirAffichageComplet();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (grilleAdapter != null) grilleAdapter.effacerSurbrillance();
        sauvegarderTousOnglets();
        // Sauvegarder la position du séparateur si elle a été définie
        if (hauteurGrillePx > 0) {
            sauvegarderPositionSeparateur(hauteurGrillePx);
        }
    }

    @Override
    public void onBackPressed() {
        if (rechercheActive) fermerRecherche();
        else super.onBackPressed();
    }

    // ═════════════════════════════════════════════════════════════════════════
    // INITIALISATION
    // ═════════════════════════════════════════════════════════════════════════

    /** Récupérer toutes les références aux vues du layout. */
    private void initialiserComposants() {
        // En-tête
        switcherTitreRecherche = findViewById(R.id.switcherTitreRecherche);
        btnToggleRecherche     = findViewById(R.id.btnToggleRecherche);
        btnHistorique          = findViewById(R.id.btnHistorique);
        btnParametres          = findViewById(R.id.btnParametres);
        champRecherche         = findViewById(R.id.champRecherche);
        btnEffacerRecherche    = findViewById(R.id.btnEffacerRecherche);
        msgRechercheVide       = findViewById(R.id.msgRechercheVide);

        // Onglets
        barreOnglets    = findViewById(R.id.barreOnglets);
        btnNouvelOnglet = findViewById(R.id.btnNouvelOnglet);

        // Zone principale
        zonePrincipale     = findViewById(R.id.zonePrincipale);
        grilleProduitsView = findViewById(R.id.grilleProduits);
        separateurDrag     = findViewById(R.id.separateurDrag);
        pillSeparateur     = findViewById(R.id.pillSeparateur);
        zoneCommande       = findViewById(R.id.zoneCommande);

        // Commande
        titreCommande     = findViewById(R.id.titreCommande);
        btnArticleLibre   = findViewById(R.id.btnArticleLibre);
        msgCommandeVide   = findViewById(R.id.msgCommandeVide);
        listeCommandeView = findViewById(R.id.listeCommande);

        // Pied de page
        totalTextView = findViewById(R.id.textTotal);
        btnVider      = findViewById(R.id.btnVider);
        btnEncaisser  = findViewById(R.id.btnEncaisser);
    }

    // ═════════════════════════════════════════════════════════════════════════
    // SÉPARATEUR DRAGGABLE — cœur de la modification 5
    // ═════════════════════════════════════════════════════════════════════════

    /**
     * Configurer le séparateur draggable.
     *
     * On utilise un GlobalLayoutListener pour attendre que le layout soit
     * mesuré et obtenir la hauteur réelle de zonePrincipale.
     * Sans cela, getHeight() retourne 0 dans onCreate().
     */
    private void configurerSeparateur() {

        // Convertir MIN_HAUTEUR_DP en pixels une seule fois
        final float densite = getResources().getDisplayMetrics().density;
        final int minHauteurPx = Math.round(MIN_HAUTEUR_DP * densite);

        // Hauteur fixe du séparateur (18dp converti en px)
        hauteurSeparateurPx = Math.round(18 * densite);

        zonePrincipale.getViewTreeObserver().addOnGlobalLayoutListener(
            new ViewTreeObserver.OnGlobalLayoutListener() {
                @Override
                public void onGlobalLayout() {
                    // Retirer le listener immédiatement pour ne pas boucler
                    zonePrincipale.getViewTreeObserver()
                            .removeOnGlobalLayoutListener(this);

                    // Mesurer la hauteur totale disponible
                    hauteurTotaleDisponible = zonePrincipale.getHeight();

                    if (hauteurTotaleDisponible <= 0) return;

                    // Calculer la hauteur initiale de la grille :
                    // soit la valeur sauvegardée, soit 40% de la zone totale
                    int hauteurSauvegardee = chargerPositionSeparateur();
                    int maxHauteurPx = Math.round(hauteurTotaleDisponible * MAX_RATIO);

                    if (hauteurSauvegardee > 0
                            && hauteurSauvegardee >= minHauteurPx
                            && hauteurSauvegardee <= maxHauteurPx) {
                        // Utiliser la position mémorisée
                        hauteurGrillePx = hauteurSauvegardee;
                    } else {
                        // Position par défaut : 40% pour la grille, 60% pour la commande
                        hauteurGrillePx = Math.round(
                                (hauteurTotaleDisponible - hauteurSeparateurPx) * 0.40f);
                        // S'assurer du respect des limites
                        hauteurGrillePx = Math.max(minHauteurPx,
                                Math.min(hauteurGrillePx, maxHauteurPx));
                    }

                    // Appliquer les hauteurs calculées
                    appliquerHauteurs(hauteurGrillePx, minHauteurPx);
                }
            }
        );

        // Configurer le OnTouchListener sur le séparateur
        separateurDrag.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {

                switch (event.getAction()) {

                    case MotionEvent.ACTION_DOWN:
                        // Mémoriser la position initiale et la hauteur courante
                        touchYInitial       = event.getRawY();
                        hauteurGrilleAuDown = grilleProduitsView.getHeight();

                        // Afficher la pill en bleu (état actif)
                        annulerMasquagePill();
                        pillSeparateur.setBackgroundResource(
                                R.drawable.separateur_pill_actif);
                        pillSeparateur.animate()
                                .alpha(1f)
                                .setDuration(100)
                                .start();
                        return true;

                    case MotionEvent.ACTION_MOVE:
                        if (hauteurTotaleDisponible <= 0) return true;

                        // Calculer le delta de déplacement
                        float deltaY = event.getRawY() - touchYInitial;

                        // Nouvelle hauteur souhaitée pour la grille
                        int nouvelleHauteur = (int) (hauteurGrilleAuDown + deltaY);

                        // Clamper entre min et max
                        int maxHauteur = Math.round(
                                hauteurTotaleDisponible * MAX_RATIO);
                        nouvelleHauteur = Math.max(minHauteurPx,
                                Math.min(nouvelleHauteur, maxHauteur));

                        // Mettre à jour en temps réel
                        hauteurGrillePx = nouvelleHauteur;
                        appliquerHauteurs(hauteurGrillePx, minHauteurPx);
                        return true;

                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        // Sauvegarder la position finale
                        sauvegarderPositionSeparateur(hauteurGrillePx);

                        // Repasser la pill en gris (état repos) et programmer le masquage
                        pillSeparateur.setBackgroundResource(
                                R.drawable.separateur_pill);
                        runnableMasquerPill = () -> pillSeparateur.animate()
                                .alpha(0f)
                                .setDuration(300)
                                .start();
                        handlerPill.postDelayed(runnableMasquerPill,
                                DELAI_MASQUAGE_PILL);
                        return true;
                }
                return false;
            }
        });
    }

    /**
     * Appliquer les hauteurs calculées à la grille et à la zone commande.
     *
     * La hauteur de la zone commande est déduite :
     *   hauteurCommande = total − hauteurGrille − hauteurSéparateur
     *
     * On veille à ce que la zone commande ait toujours au moins minHauteurPx.
     *
     * @param hauteurGrille La hauteur souhaitée pour la grille en px
     * @param minHauteur    La hauteur minimale en px (pour les deux zones)
     */
    private void appliquerHauteurs(int hauteurGrille, int minHauteur) {
        if (hauteurTotaleDisponible <= 0) return;

        // Calculer la hauteur de la zone commande
        int hauteurCommande = hauteurTotaleDisponible
                - hauteurGrille
                - hauteurSeparateurPx;

        // Garantir le minimum pour la zone commande
        if (hauteurCommande < minHauteur) {
            hauteurCommande = minHauteur;
            hauteurGrille   = hauteurTotaleDisponible
                    - hauteurCommande
                    - hauteurSeparateurPx;
        }

        // Appliquer à la grille
        ViewGroup.LayoutParams paramsGrille = grilleProduitsView.getLayoutParams();
        paramsGrille.height = hauteurGrille;
        grilleProduitsView.setLayoutParams(paramsGrille);

        // Appliquer à la zone commande
        ViewGroup.LayoutParams paramsCommande = zoneCommande.getLayoutParams();
        paramsCommande.height = hauteurCommande;
        zoneCommande.setLayoutParams(paramsCommande);
    }

    /**
     * Sauvegarder la hauteur courante de la grille en SharedPreferences.
     * @param hauteurPx Hauteur de la grille en pixels
     */
    private void sauvegarderPositionSeparateur(int hauteurPx) {
        SharedPreferences prefs = getSharedPreferences(PREFS_NOM, MODE_PRIVATE);
        prefs.edit().putInt(PREFS_HAUTEUR_GRILLE, hauteurPx).apply();
    }

    /**
     * Charger la hauteur sauvegardée de la grille depuis SharedPreferences.
     * @return La hauteur en pixels, ou 0 si aucune valeur n'a été sauvegardée.
     */
    private int chargerPositionSeparateur() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NOM, MODE_PRIVATE);
        return prefs.getInt(PREFS_HAUTEUR_GRILLE, 0);
    }

    /**
     * Annuler le Runnable de masquage de la pill s'il est en attente.
     * Appelé lors d'un nouvel ACTION_DOWN pour éviter une disparition
     * intempestive pendant un nouveau glissement.
     */
    private void annulerMasquagePill() {
        if (runnableMasquerPill != null) {
            handlerPill.removeCallbacks(runnableMasquerPill);
            runnableMasquerPill = null;
        }
    }

    // ═════════════════════════════════════════════════════════════════════════
    // ADAPTATEUR COMMANDE (créé UNE seule fois)
    // ═════════════════════════════════════════════════════════════════════════

    /**
     * Créer l'adaptateur de la liste de commande et son listener une seule fois.
     * Les actions appelaient rafraichirAffichageComplet() sans recréer l'adaptateur.
     */
    private void initialiserAdaptateurCommande() {
        commandeAdapter = new CommandeAdapter(this, commandeManager.getLignes(),
            new CommandeAdapter.OnCommandeListener() {
                @Override
                public void onDecrementerLigne(int position) {
                    commandeManager.decrementerQuantite(position);
                    sauvegarderOngletActif();
                    rafraichirAffichageComplet();

//                    mettreAJourCommande();
                    if (grilleAdapter != null) grilleAdapter.rafraichirBadges();
                }
                @Override
                public void onIncrementerLigne(int position) {
                    commandeManager.incrementerQuantite(position);
                    sauvegarderOngletActif();
                    rafraichirAffichageComplet();

                    if (grilleAdapter != null) grilleAdapter.rafraichirBadges();
                }
                @Override
                public void onModifierQuantite(int position, int nouvelleQuantite) {
                    commandeManager.modifierQuantite(position, nouvelleQuantite);
                    sauvegarderOngletActif();
                    rafraichirAffichageComplet();


                    if (grilleAdapter != null) grilleAdapter.rafraichirBadges();
                }
                @Override
                public void onSupprimerLigne(int position) {
                    commandeManager.supprimerLigne(position);
                    sauvegarderOngletActif();
                    rafraichirAffichageComplet();

                    if (grilleAdapter != null) grilleAdapter.rafraichirBadges();
                }
            });
        listeCommandeView.setAdapter(commandeAdapter);
    }

    /** Recréer l'adaptateur lors d'un changement d'onglet. */
    private void reinitialiserAdaptateurPourOnglet() {
        initialiserAdaptateurCommande();
    }

    // ═════════════════════════════════════════════════════════════════════════
    // GESTION DES ONGLETS
    // ═════════════════════════════════════════════════════════════════════════

    private void chargerOuInitialiserOnglets() {
        CommandeManager.reinitialiser();
        commandeManager = CommandeManager.getInstance();
        List<OngletCommande> ongletsDB = dbHelper.chargerOnglets();
        if (ongletsDB.isEmpty()) {
            OngletCommande premier = commandeManager.creerNouvelOnglet();
            long id = dbHelper.sauvegarderOnglet(premier, 0);
            premier.setId(id);
        } else {
            for (OngletCommande onglet : ongletsDB) {
                commandeManager.ajouterOnglet(onglet);
            }
            commandeManager.setIndexActif(0);
        }
    }

    private void configurerBarreOnglets() {
        ongletLayoutManager = new LinearLayoutManager(this,
                LinearLayoutManager.HORIZONTAL, false);
        barreOnglets.setLayoutManager(ongletLayoutManager);

        ongletAdapter = new OngletAdapter(
            this,
            commandeManager.getOnglets(),
            commandeManager.getIndexActif(),
            new OngletAdapter.OnOngletListener() {
                @Override
                public void onOngletSelectionne(int index) {
                    commandeManager.setIndexActif(index);
                    ongletAdapter.setIndexActif(index);
                    barreOnglets.smoothScrollToPosition(index);
                    reinitialiserAdaptateurPourOnglet();
                    rafraichirAffichageComplet();
                    if (grilleAdapter != null) grilleAdapter.rafraichirBadges();
                }
                @Override
                public void onRenommerOnglet(int index) {
                    afficherDialogueRenommage(index);
                }
                @Override
                public void onFermerOnglet(int index) {
                    confirmerFermetureOnglet(index);
                }
            }
        );
        barreOnglets.setAdapter(ongletAdapter);

        btnNouvelOnglet.setOnClickListener(v -> {
            OngletCommande nouvel = commandeManager.creerNouvelOnglet();
            int ordre = commandeManager.getNombreOnglets() - 1;
            long id   = dbHelper.sauvegarderOnglet(nouvel, ordre);
            nouvel.setId(id);
            ongletAdapter.mettreAJour(commandeManager.getOnglets(),
                    commandeManager.getIndexActif());
            barreOnglets.smoothScrollToPosition(commandeManager.getIndexActif());
            reinitialiserAdaptateurPourOnglet();
            rafraichirAffichageComplet();
            if (grilleAdapter != null) grilleAdapter.rafraichirBadges();
        });
    }

    private void afficherDialogueRenommage(int index) {
        OngletCommande onglet = commandeManager.getOnglets().get(index);
        EditText champNom = new EditText(this);
        champNom.setText(onglet.getNomClient());
        champNom.selectAll();
        champNom.setTextSize(18);
        new AlertDialog.Builder(this)
            .setTitle("Renommer l'onglet")
            .setView(champNom)
            .setPositiveButton("RENOMMER", (dialog, which) -> {
                String nouveauNom = champNom.getText().toString().trim();
                if (TextUtils.isEmpty(nouveauNom)) {
                    Toast.makeText(this, "Le nom ne peut pas être vide",
                        Toast.LENGTH_SHORT).show();
                    return;
                }
                onglet.setNomClient(nouveauNom);
                dbHelper.sauvegarderOnglet(onglet, index);
                ongletAdapter.mettreAJour(commandeManager.getOnglets(),
                        commandeManager.getIndexActif());
            })
            .setNegativeButton("ANNULER", null)
            .show();
    }

    private void confirmerFermetureOnglet(int index) {
        OngletCommande onglet = commandeManager.getOnglets().get(index);
        String message = onglet.estVide()
            ? "Fermer l'onglet \"" + onglet.getNomClient() + "\" ?"
            : "Fermer l'onglet \"" + onglet.getNomClient() + "\" ?\nLa commande sera annulée.";
        new AlertDialog.Builder(this)
            .setTitle("Fermer l'onglet")
            .setMessage(message)
            .setPositiveButton("FERMER", (dialog, which) -> {
                long idOnglet = onglet.getId();
                commandeManager.fermerOnglet(index);
                if (idOnglet >= 0) dbHelper.supprimerOnglet(idOnglet);
                if (commandeManager.getNombreOnglets() == 1
                        && commandeManager.getOnglets().get(0).getId() < 0) {
                    OngletCommande nouveau = commandeManager.getOnglets().get(0);
                    long newId = dbHelper.sauvegarderOnglet(nouveau, 0);
                    nouveau.setId(newId);
                }
                ongletAdapter.mettreAJour(commandeManager.getOnglets(),
                        commandeManager.getIndexActif());
                reinitialiserAdaptateurPourOnglet();
                rafraichirAffichageComplet();
                if (grilleAdapter != null) grilleAdapter.rafraichirBadges();
            })
            .setNegativeButton("ANNULER", null)
            .show();
    }

    private void sauvegarderTousOnglets() {
        List<OngletCommande> onglets = commandeManager.getOnglets();
        for (int i = 0; i < onglets.size(); i++) {
            OngletCommande onglet = onglets.get(i);
            if (onglet.getId() < 0) {
                long id = dbHelper.sauvegarderOnglet(onglet, i);
                onglet.setId(id);
            } else {
                dbHelper.sauvegarderOnglet(onglet, i);
            }
            dbHelper.sauvegarderLignesOnglet(onglet.getId(), onglet.getLignes());
        }
    }

    // ═════════════════════════════════════════════════════════════════════════
    // RECHERCHE DANS L'EN-TÊTE
    // ═════════════════════════════════════════════════════════════════════════

    private void configurerRecherche() {
        msgRechercheVide.setVisibility(View.GONE);
        rechercheActive = false;

        btnToggleRecherche.setOnClickListener(v -> {
            if (!rechercheActive) ouvrirRecherche();
            else fermerRecherche();
        });

        btnEffacerRecherche.setOnClickListener(v -> fermerRecherche());

        champRecherche.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) {}
            @Override
            public void afterTextChanged(Editable s) {
                String texte = s.toString().trim();
                btnEffacerRecherche.setVisibility(texte.isEmpty() ? View.GONE : View.VISIBLE);
                if (texte.isEmpty()) {
                    msgRechercheVide.setVisibility(View.GONE);
                    if (grilleAdapter != null) grilleAdapter.effacerSurbrillance();
                    grilleProduitsView.setSelection(0);
                } else {
                    rechercherEtScroller(texte);
                }
            }
        });
    }

    private void ouvrirRecherche() {
        rechercheActive = true;
        switcherTitreRecherche.setDisplayedChild(1);
        champRecherche.requestFocus();
        btnToggleRecherche.setImageResource(R.drawable.close_24px);
    }

    private void fermerRecherche() {
        rechercheActive = false;
        champRecherche.setText("");
        msgRechercheVide.setVisibility(View.GONE);
        if (grilleAdapter != null) grilleAdapter.effacerSurbrillance();
        grilleProduitsView.setSelection(0);
        switcherTitreRecherche.setDisplayedChild(0);
        btnToggleRecherche.setImageResource(R.drawable.search_40px);
        android.view.inputmethod.InputMethodManager imm =
            (android.view.inputmethod.InputMethodManager)
            getSystemService(android.content.Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.hideSoftInputFromWindow(champRecherche.getWindowToken(), 0);
        }
    }

    private void rechercherEtScroller(String texte) {
        if (listeProduits == null || listeProduits.isEmpty()) return;
        String textNormalise = normaliser(texte);
        int indexTrouve = -1;
        for (int i = 0; i < listeProduits.size(); i++) {
            if (normaliser(listeProduits.get(i).getNom()).startsWith(textNormalise)) {
                indexTrouve = i;
                break;
            }
        }
        if (indexTrouve >= 0) {
            msgRechercheVide.setVisibility(View.GONE);
            grilleProduitsView.setSelection(indexTrouve);
            if (grilleAdapter != null) grilleAdapter.surlignerProduit(indexTrouve);
        } else {
            msgRechercheVide.setVisibility(View.VISIBLE);
            if (grilleAdapter != null) grilleAdapter.effacerSurbrillance();
        }
    }

    private String normaliser(String texte) {
        String decompose = Normalizer.normalize(texte, Normalizer.Form.NFD);
        return decompose.replaceAll("\\p{M}", "").toLowerCase();
    }

    // ═════════════════════════════════════════════════════════════════════════
    // BOUTONS D'ACTION
    // ═════════════════════════════════════════════════════════════════════════

    private void configurerBoutons() {
        grilleProduitsView.setOnItemClickListener(
            (AdapterView<?> parent, View view, int position, long id) -> {
                if (listeProduits == null || position >= listeProduits.size()) return;
                Produit produit = listeProduits.get(position);
                commandeManager.ajouterProduit(produit);
                sauvegarderOngletActif();
                if (commandeAdapter != null) commandeAdapter.notifyDataSetChanged();
                rafraichirAffichageComplet();
                animerBouton(view);
                if (grilleAdapter != null) grilleAdapter.rafraichirBadges();
            }
        );

        btnArticleLibre.setOnClickListener(v -> afficherDialogueArticleLibre());
        btnEncaisser.setOnClickListener(v -> {
            if (commandeManager.estVide()) {
                Toast.makeText(this, "La commande est vide !", Toast.LENGTH_SHORT).show();
            } else {
                startActivity(new Intent(this, PaiementActivity.class));
            }
        });
        btnVider.setOnClickListener(v -> {
            if (!commandeManager.estVide()) confirmerVideCommande();
        });
        btnParametres.setOnClickListener(v ->
            startActivity(new Intent(this, ProduitsActivity.class)));
        btnHistorique.setOnClickListener(v ->
            startActivity(new Intent(this, HistoriqueActivity.class)));
    }

    // ═════════════════════════════════════════════════════════════════════════
    // AFFICHAGE DE LA COMMANDE
    // ═════════════════════════════════════════════════════════════════════════

    private void chargerProduits() {
        String ordreSQL = TriProduits.getOrdreSQL(this);
        listeProduits = dbHelper.getTousProduits(ordreSQL);
        if (grilleAdapter == null) {
            grilleAdapter = new ProduitGrilleAdapter(this, listeProduits);
            grilleProduitsView.setAdapter(grilleAdapter);
        } else {
            grilleAdapter.mettreAJourListe(listeProduits);
        }
    }

    /**
     * Rafraîchir l'affichage de la commande (titre compteur, total, boutons).
     * N'utilise PAS new CommandeAdapter() — appelle notifyDataSetChanged().
     */
    private void rafraichirAffichageComplet() {
        // Titre avec compteur d'articles
        int nbLignes = commandeManager.getLignes().size();
        if (nbLignes == 0) {
            titreCommande.setText("COMMANDE EN COURS");
        } else if (nbLignes == 1) {
            titreCommande.setText("COMMANDE EN COURS (1 article)");
        } else {
            titreCommande.setText("COMMANDE EN COURS (" + nbLignes + " articles)");
        }

        if (commandeAdapter != null) commandeAdapter.notifyDataSetChanged();

        if (commandeManager.estVide()) {
            msgCommandeVide.setVisibility(View.VISIBLE);
            listeCommandeView.setVisibility(View.GONE);
        } else {
            msgCommandeVide.setVisibility(View.GONE);
            listeCommandeView.setVisibility(View.VISIBLE);
        }

        totalTextView.setText(UtilPrix.formatPrix(commandeManager.getTotal()));
        boolean nonVide = !commandeManager.estVide();
        btnEncaisser.setEnabled(nonVide);
        btnVider.setEnabled(nonVide);
    }

    private void sauvegarderOngletActif() {
        OngletCommande actif = commandeManager.getOngletActif();
        if (actif != null && actif.getId() >= 0) {
            dbHelper.sauvegarderLignesOnglet(actif.getId(), actif.getLignes());
        }
    }

    // ═════════════════════════════════════════════════════════════════════════
    // DIALOGUE ARTICLE LIBRE
    // ═════════════════════════════════════════════════════════════════════════

    private void afficherDialogueArticleLibre() {
        android.view.LayoutInflater inflater =
                android.view.LayoutInflater.from(this);
        View vueDialogue = inflater.inflate(R.layout.dialogue_article_libre, null);

        EditText editNom      = vueDialogue.findViewById(R.id.editNomArticleLibre);
        EditText editPrix     = vueDialogue.findViewById(R.id.editPrixArticleLibre);
        EditText editQuantite = vueDialogue.findViewById(R.id.editQuantiteArticleLibre);
        TextView msgErreur    = vueDialogue.findViewById(R.id.msgErreurArticleLibre);
        editQuantite.setText("1");

        AlertDialog dialogue = new AlertDialog.Builder(this)
            .setTitle("Article libre")
            .setView(vueDialogue)
            .setPositiveButton("AJOUTER", null)
            .setNegativeButton("ANNULER", null)
            .create();
        dialogue.show();

        dialogue.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String nom     = editNom.getText().toString().trim();
            String prixStr = editPrix.getText().toString().trim();
            String qteStr  = editQuantite.getText().toString().trim();
            if (TextUtils.isEmpty(prixStr)) {
                msgErreur.setText("Le prix est obligatoire.");
                msgErreur.setVisibility(View.VISIBLE);
                return;
            }
            double prix;
            try {
                prix = Double.parseDouble(prixStr);
            } catch (NumberFormatException e) {
                msgErreur.setText("Prix invalide.");
                msgErreur.setVisibility(View.VISIBLE);
                return;
            }
            if (prix <= 0) {
                msgErreur.setText("Le prix doit être supérieur à 0.");
                msgErreur.setVisibility(View.VISIBLE);
                return;
            }
            int quantite = 1;
            if (!TextUtils.isEmpty(qteStr)) {
                try {
                    quantite = Integer.parseInt(qteStr);
                } catch (NumberFormatException e) {
                    msgErreur.setText("Quantité invalide.");
                    msgErreur.setVisibility(View.VISIBLE);
                    return;
                }
                if (quantite <= 0) {
                    msgErreur.setText("La quantité doit être ≥ 1.");
                    msgErreur.setVisibility(View.VISIBLE);
                    return;
                }
            }
            OngletCommande actif = commandeManager.getOngletActif();
            if (actif != null) actif.ajouterArticleLibre(nom, prix, quantite);
            sauvegarderOngletActif();
            reinitialiserAdaptateurPourOnglet();
            rafraichirAffichageComplet();
            dialogue.dismiss();
            String nomFinal = TextUtils.isEmpty(nom) ? "Article divers" : nom;
            Toast.makeText(this, "\"" + nomFinal + "\" ajouté.", Toast.LENGTH_SHORT).show();
        });
    }

    // ═════════════════════════════════════════════════════════════════════════
    // DIALOGUE VIDER
    // ═════════════════════════════════════════════════════════════════════════

    private void confirmerVideCommande() {
        new AlertDialog.Builder(this)
            .setTitle("Vider la commande ?")
            .setMessage("Tous les articles de cet onglet seront supprimés.")
            .setPositiveButton("OUI, VIDER", (dialog, which) -> {
                commandeManager.viderCommande();
                sauvegarderOngletActif();
                reinitialiserAdaptateurPourOnglet();
                rafraichirAffichageComplet();
                if (grilleAdapter != null) grilleAdapter.rafraichirBadges();
                Toast.makeText(this, "Commande vidée", Toast.LENGTH_SHORT).show();
            })
            .setNegativeButton("ANNULER", null)
            .show();
    }

    // ═════════════════════════════════════════════════════════════════════════
    // UTILITAIRES
    // ═════════════════════════════════════════════════════════════════════════

    /**
     * Nettoyer le Handler de la pill au moment de la destruction de l'Activity.
     * Évite les leaks mémoire si le Runnable se déclenchait après destruction.
     */
    @Override
    protected void onDestroy() {
        super.onDestroy();
        // Annuler tout Runnable de masquage de pill encore en attente
        if (runnableMasquerPill != null) {
            handlerPill.removeCallbacks(runnableMasquerPill);
            runnableMasquerPill = null;
        }
    }

    private void animerBouton(View view) {
        view.setAlpha(0.5f);
        view.animate().alpha(1.0f).setDuration(150).start();
    }
}
