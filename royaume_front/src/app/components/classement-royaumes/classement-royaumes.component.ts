import { DecimalPipe } from '@angular/common';
import { Component, inject, Input, OnInit } from '@angular/core';

import { ClassementJoueurResponse } from '../../models/classement-joueur-response';
import { Royaume } from '../../models/royaume.model';
import { RoyaumeService } from '../../services/royaume/royaume-service.service';

@Component({
  selector: 'app-classement-royaumes',
  standalone: true,
  imports: [DecimalPipe],
  styleUrl: './classement-royaumes.component.css',
  templateUrl: './classement-royaumes.component.html',
})
export class ClassementRoyaumes implements OnInit {


  private royaumeService = inject(RoyaumeService);

  @Input({ required: true }) royaume!: Royaume;

  @Input({ required: true }) partieId!: number;

  classement: ClassementJoueurResponse[] = [];

  chargement = true;
  erreur = false;
  ngOnInit(): void {
    this.chargerClassement();
  }

  chargerClassement(): void {

    this.chargement = true;
    this.erreur = false;

    this.royaumeService.getClassementParPartie(this.partieId)
      .subscribe({
        next: (classement) => {
          this.classement = classement;
          this.chargement = false;
        },
        error: (err) => {
          console.error('Erreur lors du chargement du classement', err);
          this.erreur = true;
          this.chargement = false;
        }
      });
  }
}