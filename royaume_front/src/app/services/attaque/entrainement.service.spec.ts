import { provideHttpClient } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { SessionEntrainementService } from './entrainement.service';

describe('SessionEntrainementService', () => {
  let service: SessionEntrainementService;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient()],
    });
    service = TestBed.inject(SessionEntrainementService);
  });

  it('should be created', () => {
    expect(service).toBeTruthy();
  });
});
