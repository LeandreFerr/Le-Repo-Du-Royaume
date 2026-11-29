import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { SessionEntrainement } from './session-entrainement.component';

describe('SessionEntrainement', () => {
  let component: SessionEntrainement;
  let fixture: ComponentFixture<SessionEntrainement>;
  let httpTesting: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [SessionEntrainement],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    httpTesting = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(SessionEntrainement);
    component = fixture.componentInstance;
    fixture.componentRef.setInput('royaume', {
      id: 1,
      nom: 'Canardia',
      populationDisponible: 100,
    } as any);
    fixture.detectChanges();

    httpTesting.expectOne('/api/sessions-entrainement/royaume/1/garnison').flush([]);
    httpTesting.expectOne('/api/sessions-entrainement/royaume/1/sessions?finalisee=false').flush([]);
    httpTesting.expectOne('/api/sessions-entrainement/royaume/1/sessions?finalisee=true').flush([]);

    await fixture.whenStable();
  });

  afterEach(() => {
    httpTesting.verify();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
