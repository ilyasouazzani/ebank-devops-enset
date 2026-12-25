import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { bootstrapApplication } from '@angular/platform-browser';
import Keycloak from 'keycloak-js';

type Credit = {reference:string;amount:number;months:number;channel:string;status:string;reason?:string};
@Component({
  selector:'app-root', standalone:true, imports:[CommonModule,FormsModule],
  template: `
  <header><div><strong>E-Bank</strong> <small>Projet universitaire · données fictives</small></div><button (click)="logout()">Déconnexion</button></header>
  <main>
  <p *ngIf="message" role="status">{{message}}</p>
  <p *ngIf="!ready">Connexion au serveur de démonstration...</p>
  <ng-container *ngIf="ready">
    <section *ngIf="!advisor"><h2>Nouvelle demande fictive</h2>
     <form (ngSubmit)="review()"><label>Montant (MAD)<input type="number" [(ngModel)]="amount" name="amount" min="1" required></label>
     <label>Durée (mois)<input type="number" [(ngModel)]="months" name="months" min="1" max="360" required></label><button type="submit">Vérifier</button></form>
     <div *ngIf="pending"><p>{{pending.amount}} MAD · {{pending.months}} mois</p><button (click)="submit()" [disabled]="busy">Confirmer la demande de démonstration</button> <button (click)="pending=null">Annuler</button></div>
     <button (click)="createLink()">Générer un code d'association</button> <code *ngIf="linkCode">{{linkCode}}</code>
    </section>
    <section *ngIf="advisor"><h2>Indicateurs conseiller</h2>
       <label>Du<input type="date" [(ngModel)]="from"></label><label>Au<input type="date" [(ngModel)]="to"></label><button (click)="refresh()">Filtrer</button>
       <div class="tiles"><article *ngFor="let entry of metrics | keyvalue">{{entry.key}}<strong>{{entry.value}}</strong></article></div>
    </section>
    <section><h2>{{advisor?'Demandes clients':'Mes demandes'}}</h2><button (click)="refresh()">Actualiser</button>
    <article *ngFor="let c of credits"><h3>{{c.amount}} MAD — {{c.status}}</h3><p>{{c.months}} mois · {{c.channel}} · {{c.reference}}</p><p *ngIf="c.reason">Motif : {{c.reason}}</p>
      <div *ngIf="advisor && c.status==='PENDING'">
        <label>Motif<input [(ngModel)]="reasons[c.reference]" placeholder="Motif de décision fictive"></label>
        <button (click)="decide(c,'ACCEPTED')">Accepter</button> <button (click)="decide(c,'REFUSED')">Refuser</button>
      </div></article></section>
    <section *ngIf="!advisor"><h2>Notifications</h2><article *ngFor="let n of notices">{{n.reference}} — {{n.status}} : {{n.reason}}</article></section>
  </ng-container></main>`
})
class App implements OnInit {
  kc=new Keycloak({url:'http://localhost:8089',realm:'ebank',clientId:'angular-demo'});
  ready=false; advisor=false; busy=false; message=''; amount=1000; months=12;
  pending:{amount:number;months:number;requestId:string}|null=null;
  linkCode=''; credits:Credit[]=[]; notices:any[]=[]; reasons:Record<string,string>={};
  metrics:Record<string,number>={}; from=''; to='';
  async ngOnInit(){try{this.ready=await this.kc.init({onLoad:'login-required',pkceMethod:'S256',checkLoginIframe:false});this.advisor=this.kc.hasRealmRole('CONSEILLER');await this.refresh();}catch(e){this.message=String(e)}}
  async api(path:string,method='GET',data?:unknown){await this.kc.updateToken(30);const response=await fetch(path,{method,headers:{Authorization:'Bearer '+this.kc.token,'Content-Type':'application/json'},body:data===undefined?undefined:JSON.stringify(data)});if(!response.ok)throw Error('HTTP '+response.status);return response.json()}
  async refresh(){try{this.credits=await this.api(this.advisor?'/api/advisor/credits':'/api/credits');if(this.advisor){const q=new URLSearchParams();if(this.from)q.set('from',this.from+'T00:00:00Z');if(this.to)q.set('to',this.to+'T23:59:59Z');this.metrics=await this.api('/api/advisor/dashboard?'+q)}else{this.notices=await this.api('/api/notifications')}}catch(e){this.message=String(e)}}
  review(){if(!(this.amount>0&&Number.isInteger(this.months)&&this.months>=1&&this.months<=360)){this.message='Montant ou durée invalide';return;}this.pending={amount:this.amount,months:this.months,requestId:crypto.randomUUID()}}
  async submit(){if(!this.pending||this.busy)return;this.busy=true;try{const d=await this.api('/api/credits','POST',this.pending);this.message='Référence : '+d.reference;this.pending=null;await this.refresh()}catch(e){this.message=String(e)}finally{this.busy=false}}
  async createLink(){try{this.linkCode=(await this.api('/api/link','POST')).code}catch(e){this.message=String(e)}}
  async decide(c:Credit,status:string){const reason=this.reasons[c.reference]?.trim();if(!reason){this.message='Motif requis';return;}try{await this.api('/api/advisor/credits/'+c.reference,'PUT',{status,reason});await this.refresh()}catch(e){this.message=String(e)}}
  logout(){return this.kc.logout({redirectUri:location.origin})}
}
bootstrapApplication(App);
