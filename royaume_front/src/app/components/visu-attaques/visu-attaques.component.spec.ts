import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { VisuAttaques } from './visu-attaques.component';

describe('VisuAttaques', () => {
  let component: VisuAttaques;
  let fixture: ComponentFixture<VisuAttaques>;
  let httpMock: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [VisuAttaques],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    fixture = TestBed.createComponent(VisuAttaques);
    component = fixture.componentInstance;
    component.royaumeId = 18;
    httpMock = TestBed.inject(HttpTestingController);
    fixture.detectChanges();

    const req = httpMock.expectOne('/api/attaques');
    req.flush([]);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('should create and bind royaumeId', () => {
    expect(component).toBeTruthy();
    expect(component.idUtilisateur()).toBe(18);
  });

  it('displays incoming ALLER attacks for the defender and normalizes UTC dates', () => {
    component.attaques.set([
      {
        id: 1,
        attaquantId: 99,
        attaquantNom: 'Ennemi',
        defenseurId: 18,
        defenseurNom: 'MonRoyaume',
        troupesEnvoyees: [{ type: 'ARCHER', quantite: 5 }],
        butin: [],
        dateDepart: '2026-11-29T14:00:00',
        dateImpact: '2026-11-29T15:00:00',
        dateRetourPrevue: null,
        tempsTrajet: 'PT1H',
        victoireAttaquant: false,
        statut: 'ALLER',
      },
      {
        id: 2,
        attaquantId: 99,
        attaquantNom: 'Ennemi',
        defenseurId: 18,
        defenseurNom: 'MonRoyaume',
        troupesEnvoyees: [{ type: 'ARCHER', quantite: 5 }],
        butin: [],
        dateDepart: '2026-11-29T12:00:00',
        dateImpact: '2026-11-29T13:00:00',
        dateRetourPrevue: '2026-11-29T14:00:00',
        tempsTrajet: 'PT1H',
        victoireAttaquant: true,
        statut: 'RETOUR',
      },
    ]);

    expect(component.attaquesEnCours().map((a) => a.id)).toEqual([1]);
    expect(component.estAttaqueEntrante(component.attaquesEnCours()[0])).toBe(true);
    expect(component.normaliserDate('2026-11-29T15:00:00')).toBe('2026-11-29T15:00:00Z');
  });
});
