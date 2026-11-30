import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { vi } from 'vitest';

import { KingdomBuildingsComponent } from './kingdom-buildings.component';
import { TypeBatiment } from '../../../models/batiment.model';
import { Ressource } from '../../../models/ressource.model';
import { Royaume } from '../../../models/royaume.model';
import { RoyaumeService } from '../../../services/royaume/royaume-service.service';

describe('KingdomBuildingsComponent', () => {
  const royaumeMock: Royaume = {
    id: 1,
    nom: 'RoyaumeTest',
    peuple: {
      id: 1,
      nom: 'Humains',
      titreSouverain: 'Roi',
      attraction: 1,
      capaciteSpeciale: null
    },
    niveau: 2,
    pseudoJoueur: 'Joueur1',
    populationDisponible: 100,
    populationOuvriere: 0,
    populationEnEntrainement: 0,
    populationMilitaire: 0,
    enRuine: false,
    bonusCroissance: 0.12,
    ressources: [],
    batiments: [
      {
        id: 10,
        nom: 'Scierie',
        type: TypeBatiment.PRODUCTION,
        niveau: 2,
        pointsDeVie: 350,
        pointsDeVieMax: 700,
        enConstruction: false,
        montantReparationEnCours: 0,
        typeRessource: Ressource.BOIS,
        productionBaseHeure: 10
      },
      {
        id: 11,
        nom: 'Maison',
        type: TypeBatiment.MAISON,
        niveau: 1,
        pointsDeVie: 200,
        pointsDeVieMax: 200,
        enConstruction: false,
        montantReparationEnCours: 0,
        bonusPropre: 0.12
      }
    ]
  };

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [KingdomBuildingsComponent],
      providers: [
        {
          provide: RoyaumeService,
          useValue: {
            serverClockOffsetMs: 0,
            getChantiersRoyaume: vi.fn(() => of([]))
          }
        }
      ]
    }).compileComponents();
  });

  it('multiplie les productions et la croissance des maisons par vitesseJeu avec repli sur 1', () => {
    const fixture = TestBed.createComponent(KingdomBuildingsComponent);
    const component = fixture.componentInstance;
    component.royaume = royaumeMock;
    const scierie = royaumeMock.batiments[0];
    const maison = royaumeMock.batiments[1];

    component.vitesseJeu = 1;
    fixture.detectChanges();
    expect(component.getProductionBatimentHeure(scierie)).toBe(20);
    expect(component.getCroissanceMaisonPct(maison)).toBeCloseTo(12);
    expect(component.getProductionPopulationMaison(maison)).toBeCloseTo(12);

    component.vitesseJeu = 20;
    expect(component.getProductionBatimentHeure(scierie)).toBe(400);
    expect(component.getCroissanceMaisonPct(maison)).toBeCloseTo(240);
    expect(component.getProductionPopulationMaison(maison)).toBeCloseTo(240);

    component.vitesseJeu = 0;
    expect(component.getProductionBatimentHeure(scierie)).toBe(20);
    expect(component.getCroissanceMaisonPct(maison)).toBeCloseTo(12);

    component.vitesseJeu = Number.NaN;
    expect(component.getProductionPopulationMaison(maison)).toBeCloseTo(12);

    // Reste stable même si toute la population est assignée aux chantiers
    component.vitesseJeu = 1;
    component.royaume = {
      ...royaumeMock,
      populationDisponible: 0,
      populationOuvriere: 100
    };
    expect(component.getProductionPopulationMaison(maison)).toBeCloseTo(12);

    // Retombe à 0 si la population totale du royaume est nulle
    component.royaume = {
      ...royaumeMock,
      populationDisponible: 0,
      populationOuvriere: 0,
      populationEnEntrainement: 0,
      populationMilitaire: 0
    };
    expect(component.getProductionPopulationMaison(maison)).toBe(0);
  });
});
