import { Component, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { keycloak } from '../main';

type Credit = { reference:string; amount:number; durationMonths:number; status:string; decisionReason?:string; submittedAt:string; channel:string };
type Notice = { reference:string; status:string; reason?:string; createdAt:string };

@Component({selector:'app-workspace',standalone:true,imports:[CommonModule,FormsModule],template:`
<div class="app-shell">
  <header class="navbar navbar-expand-lg app-nav"><div class="container-fluid px-4 px-xl-5">
    <a class="brand" href="#"><span class="brand-mark"><i class="bi bi-bank2"></i></span><span>E-Bank <small>ESPACE CRÉDIT</small></span></a>
    <div class="nav-actions"><span class="secure-label"><i class="bi bi-shield-check"></i> Session sécurisée</span>
      <button class="btn btn-outline-secondary btn-sm" *ngIf="!signedIn" (click)="login()">Se connecter</button>
      <span class="user-pill" *ngIf="signedIn"><i class="bi bi-person-circle"></i> {{username}}</span>
      <button class="btn btn-link btn-sm" *ngIf="signedIn" (click)="logout()">Déconnexion</button></div>
  </div></header>
  <main class="container-fluid px-4 px-xl-5 py-4 py-lg-5">
    <section class="welcome-row"><div><div class="eyebrow">ESPACE PERSONNEL</div><h1>{{advisor ? 'Pilotage des demandes' : 'Vos projets, notre accompagnement.'}}</h1>
      <p class="lead-copy">{{advisor ? 'Suivez les demandes et prenez vos décisions en toute clarté.' : 'Déposez et suivez vos demandes de crédit depuis un espace unique.'}}</p></div>
      <div class="date-chip"><i class="bi bi-calendar3"></i> {{today | date:'longDate':'':'fr'}}</div></section>
    <div class="alert alert-light border d-flex align-items-center gap-2" *ngIf="!signedIn"><i class="bi bi-info-circle"></i> Connectez-vous pour accéder à vos demandes. <button class="btn btn-sm btn-dark ms-auto" (click)="login()">Connexion sécurisée</button></div>
    <ng-container *ngIf="signedIn">
      <section *ngIf="advisor" class="dashboard-grid mb-4">
        <article class="metric-card"><span>EN ATTENTE</span><strong>{{dashboard.pending}}</strong><i class="bi bi-hourglass-split"></i></article>
        <article class="metric-card"><span>ACCEPTÉES</span><strong>{{dashboard.accepted}}</strong><i class="bi bi-check2-circle"></i></article>
        <article class="metric-card"><span>REFUSÉES</span><strong>{{dashboard.refused}}</strong><i class="bi bi-x-circle"></i></article>
        <article class="metric-card"><span>DÉLAI MOYEN</span><strong>{{dashboard.averageDecisionHours | number:'1.0-1'}} <small>h</small></strong><i class="bi bi-clock-history"></i></article>
      </section>
      <section *ngIf="advisor" class="panel mb-4"><div class="panel-head"><div><h2>Demandes à examiner</h2><p>Filtrez les dépôts par période.</p></div><div class="date-filters"><label>Du <input class="form-control form-control-sm" type="date" [(ngModel)]="from"></label><label>Au <input class="form-control form-control-sm" type="date" [(ngModel)]="to"></label><button class="btn btn-dark btn-sm" (click)="loadAdvisor()">Appliquer</button></div></div>
        <div class="table-responsive"><table class="table align-middle"><thead><tr><th>Référence</th><th>Déposée le</th><th>Montant</th><th>Durée</th><th>Canal</th><th>Statut</th><th>Décision</th></tr></thead><tbody>
          <tr *ngFor="let item of applications"><td class="ref">{{item.reference}}</td><td>{{item.submittedAt | date:'dd/MM/yyyy'}}</td><td>{{item.amount | number}} €</td><td>{{item.durationMonths}} mois</td><td>{{item.channel}}</td><td><span class="status" [class.pending]="item.status==='PENDING'">{{label(item.status)}}</span></td><td><button class="btn btn-outline-dark btn-sm" *ngIf="item.status==='PENDING'" (click)="decide(item,'ACCEPTED')">Accepter</button> <button class="btn btn-outline-secondary btn-sm" *ngIf="item.status==='PENDING'" (click)="decide(item,'REFUSED')">Refuser</button><span class="text-muted small" *ngIf="item.status!=='PENDING'">{{item.decisionReason}}</span></td></tr>
          <tr *ngIf="!applications.length"><td colspan="7" class="empty">Aucune demande sur cette période.</td></tr></tbody></table></div></section>
      <div class="client-grid" *ngIf="!advisor">
        <section class="panel request-panel"><div class="eyebrow">NOUVELLE DEMANDE</div><h2>Parlons de votre projet</h2><p>Quelques informations suffisent pour transmettre votre dossier à un conseiller.</p>
          <form (ngSubmit)="submit()"><div class="mb-3"><label class="form-label" for="amount">Montant souhaité</label><div class="input-group"><input id="amount" class="form-control" type="number" min="100" max="100000000" step="100" [(ngModel)]="amount" name="amount" required><span class="input-group-text">€</span></div><div class="form-text">Entre 100 € et 100 000 000 €</div></div>
          <div class="mb-4"><label class="form-label" for="duration">Durée de remboursement</label><select id="duration" class="form-select" [(ngModel)]="duration" name="duration"><option [ngValue]="12">12 mois</option><option [ngValue]="24">24 mois</option><option [ngValue]="36">36 mois</option><option [ngValue]="60">60 mois</option><option [ngValue]="120">120 mois</option><option [ngValue]="240">240 mois</option></select></div>
          <button class="btn btn-primary w-100" [disabled]="busy">{{busy?'Envoi…':'Confirmer le dépôt'}} <i class="bi bi-arrow-right ms-1"></i></button></form>
          <div class="success-note mt-3" *ngIf="confirmation"><i class="bi bi-check-circle"></i> Demande transmise — référence <strong>{{confirmation}}</strong></div>
          <div class="error-note mt-3" *ngIf="error">{{error}}</div></section>
        <section class="panel side-panel"><div class="panel-head"><div><h2>Suivre sur Telegram</h2><p>Associez votre compte pour déposer et consulter vos demandes dans le chatbot.</p></div><i class="bi bi-telegram telegram-icon"></i></div>
          <div class="link-box" *ngIf="!linkCode"><span class="step">1</span><span>Créez un code de liaison depuis votre session E-Bank.</span><button class="btn btn-outline-dark btn-sm" (click)="createLink()">Générer un code</button></div>
          <div class="code-box" *ngIf="linkCode"><div class="eyebrow">CODE À USAGE UNIQUE · 10 MIN</div><strong>{{linkCode}}</strong><p>Dans Telegram, envoyez <code>/credit {{linkCode}}</code> au bot E-Bank.</p><button class="btn btn-link btn-sm p-0" (click)="linkCode='';">Masquer le code</button></div>
          <div class="steps-copy"><div><span>01</span><p>Le bot recueille le montant et la durée.</p></div><div><span>02</span><p>Vous confirmez le récapitulatif avant l'envoi.</p></div><div><span>03</span><p>La demande apparaît ici avec sa référence.</p></div></div></section>
      </div>
      <section *ngIf="!advisor" class="panel mt-4"><div class="panel-head"><div><h2>Mes demandes</h2><p>Les dépôts web et Telegram apparaissent ensemble.</p></div><button class="btn btn-outline-secondary btn-sm" (click)="loadMine()"><i class="bi bi-arrow-clockwise"></i> Actualiser</button></div>
        <div class="table-responsive"><table class="table align-middle"><thead><tr><th>Référence</th><th>Date</th><th>Montant</th><th>Durée</th><th>Canal</th><th>Statut</th><th>Décision</th></tr></thead><tbody><tr *ngFor="let item of applications"><td class="ref">{{item.reference}}</td><td>{{item.submittedAt|date:'dd/MM/yyyy'}}</td><td>{{item.amount|number}} €</td><td>{{item.durationMonths}} mois</td><td>{{item.channel}}</td><td><span class="status" [class.pending]="item.status==='PENDING'">{{label(item.status)}}</span></td><td>{{item.decisionReason||'—'}}</td></tr><tr *ngIf="!applications.length"><td colspan="7" class="empty">Vos demandes apparaîtront ici après leur dépôt.</td></tr></tbody></table></div></section>
      <section class="panel mt-4" *ngIf="!advisor"><div class="panel-head"><div><h2>Notifications</h2><p>Décisions de vos demandes de crédit.</p></div></div><div class="notice-row" *ngFor="let n of notices"><i class="bi bi-bell"></i><span><strong>{{n.reference}}</strong> — {{label(n.status)}}. {{n.reason}}</span><small>{{n.createdAt|date:'dd/MM/yyyy HH:mm'}}</small></div><p class="empty" *ngIf="!notices.length">Aucune notification pour le moment.</p></section>
    </ng-container>
  </main>
  <footer class="container-fluid px-4 px-xl-5"><span>E-Bank <span class="text-muted">· Banque en ligne sécurisée</span></span><span><i class="bi bi-lock"></i> Vos données sont protégées</span></footer>
</div>`})
export class WorkspaceComponent {
  private http=inject(HttpClient);
  readonly today=new Date(); signedIn=!!keycloak.authenticated; username=String(keycloak.tokenParsed?.['preferred_username']||'');
  advisor=Array.isArray((keycloak.tokenParsed?.['realm_access'] as any)?.roles)&&((keycloak.tokenParsed?.['realm_access'] as any).roles as string[]).includes('CONSEILLER');
  amount=12000; duration=36; busy=false; confirmation=''; error=''; linkCode=''; applications:Credit[]=[]; notices:Notice[]=[];
  from=new Date(Date.now()-30*86400000).toISOString().slice(0,10); to=this.today.toISOString().slice(0,10);
  dashboard={pending:0,accepted:0,refused:0,averageDecisionHours:0};
  constructor(){if(this.signedIn){this.advisor?this.loadAdvisor():this.loadMine();if(!this.advisor)this.loadNotices();}}
  login(){keycloak.login();} logout(){keycloak.logout({redirectUri:location.origin});}
  submit(){this.busy=true;this.error='';this.http.post<Credit>('/api/credit-service/api/credit-applications',{amount:this.amount,durationMonths:this.duration}).subscribe({next:r=>{this.confirmation=r.reference;this.busy=false;this.loadMine();},error:()=>{this.error='Le dépôt a échoué. Réessayez dans quelques instants.';this.busy=false;}});}
  createLink(){this.http.post<{code:string}>('/api/credit-service/api/credit-applications/telegram-link',{}).subscribe({next:r=>this.linkCode=r.code,error:()=>this.error='Impossible de générer le code de liaison.'});}
  loadMine(){this.http.get<Credit[]>('/api/credit-service/api/credit-applications/mine').subscribe({next:r=>this.applications=r,error:()=>this.applications=[]});}
  loadNotices(){this.http.get<Notice[]>('/api/notification-service/api/notifications').subscribe({next:r=>this.notices=r,error:()=>this.notices=[]});}
  loadAdvisor(){const q=`from=${this.from}&to=${this.to}`;this.http.get<any>(`/api/credit-service/api/credit-applications/dashboard?${q}`).subscribe({next:r=>this.dashboard=r});this.http.get<Credit[]>(`/api/credit-service/api/credit-applications?${q}`).subscribe({next:r=>this.applications=r});}
  decide(item:Credit,decision:'ACCEPTED'|'REFUSED'){const reason=window.prompt(`Motif de la décision pour ${item.reference}`);if(!reason?.trim())return;this.http.post(`/api/credit-service/api/credit-applications/${item.reference}/decision`,{decision,reason}).subscribe({next:()=>this.loadAdvisor()});}
  label(status:string){return ({PENDING:'En attente',ACCEPTED:'Acceptée',REFUSED:'Refusée'} as Record<string,string>)[status]||status;}
}
