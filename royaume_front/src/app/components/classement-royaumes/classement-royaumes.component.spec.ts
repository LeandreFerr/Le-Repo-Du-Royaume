import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ClassementRoyaumes } from './classement-royaumes.component';

describe('ClassementRoyaumes', () => {
  let component: ClassementRoyaumes;
  let fixture: ComponentFixture<ClassementRoyaumes>;
  let httpTesting: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ClassementRoyaumes],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    httpTesting = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(ClassementRoyaumes);
    component = fixture.componentInstance;
    fixture.componentRef.setInput('royaume', { id: 1, nom: 'Canardia' } as any);
    fixture.componentRef.setInput('partieId', 1);
    fixture.detectChanges();

    const req = httpTesting.expectOne('/api/classement/partie/1');
    req.flush([
      {
        pseudoJoueur: 'Kat',
        nomRoyaume: 'Canardia',
        niveau: 2,
        population: 140,
        or: 500,
        position: 1,
      },
    ]);

    await fixture.whenStable();
  });

  afterEach(() => {
    httpTesting.verify();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
    expect(component.classement.length).toBe(1);
    expect(component.chargement).toBe(false);
  });
});
