import { Component, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import { finalize } from 'rxjs';
import { keycloak } from '../main';

type Credit = { reference:string; amount:number; durationMonths:number; status:string; decisionReason?:string; submittedAt:string; channel:string };
type Notice = { reference:string; status:string; reason?:string; createdAt:string };
type Customer = { id:number; name:string; email:string };
type BankAccount = { id:string; type:string; balance:number; createdAt:string; customerId:number; customer?:Customer };

@Component({selector:'app-workspace',standalone:true,imports:[CommonModule,FormsModule],templateUrl:'./workspace.component.html'})
export class WorkspaceComponent {
  private http=inject(HttpClient);
  readonly today=new Date(); signedIn=!!keycloak.authenticated; username=String(keycloak.tokenParsed?.['preferred_username']||'');
  advisor=Array.isArray((keycloak.tokenParsed?.['realm_access'] as any)?.roles)&&((keycloak.tokenParsed?.['realm_access'] as any).roles as string[]).includes('CONSEILLER');
  amount=12000; duration=36; submitting=signal(false); confirmation=signal(''); error=signal(''); applications:Credit[]=[]; notices:Notice[]=[];
  activeSection:'credit'|'customers'|'accounts'='credit';
  customers:Customer[]=[]; accounts:BankAccount[]=[]; customerSearch=''; accountSearch='';
  selectedCustomer=signal<Customer|null>(null); selectedAccount=signal<BankAccount|null>(null);
  customerDetailsLoading=signal(false); accountDetailsLoading=signal(false); directoryError=signal('');
  telegramCode=signal(''); telegramLinkBusy=signal(false); telegramLinkError=signal('');
  from=new Date(Date.now()-30*86400000).toISOString().slice(0,10); to=this.today.toISOString().slice(0,10);
  dashboard={pending:0,accepted:0,refused:0,averageDecisionHours:0};
  constructor(){if(this.signedIn){this.advisor?this.loadAdvisor():this.loadMine();if(!this.advisor)this.loadNotices();}}
  get filteredCustomers(){const query=this.customerSearch.trim().toLowerCase();return this.customers.filter(c=>!query||String(c.id).includes(query)||c.name.toLowerCase().includes(query)||c.email.toLowerCase().includes(query));}
  get filteredAccounts(){const query=this.accountSearch.trim().toLowerCase();return this.accounts.filter(a=>!query||a.id.toLowerCase().includes(query)||a.type.toLowerCase().includes(query)||String(a.customerId).includes(query));}
  setSection(section:'credit'|'customers'|'accounts'){this.activeSection=section;this.directoryError.set('');if(section==='customers')this.loadCustomers();if(section==='accounts')this.loadAccounts();}
  loadCustomers(){this.selectedCustomer.set(null);this.directoryError.set('');this.http.get<Customer[]>('/api/customer-service/customers').subscribe({next:r=>this.customers=r,error:()=>this.directoryError.set('Impossible de charger les clients.')});}
  loadAccounts(){this.selectedAccount.set(null);this.directoryError.set('');this.http.get<BankAccount[]>('/api/ebank-service/accounts').subscribe({next:r=>this.accounts=r,error:()=>this.directoryError.set('Impossible de charger les comptes.')});}
  showCustomer(customer:Customer){this.customerDetailsLoading.set(true);this.selectedCustomer.set(null);this.directoryError.set('');this.http.get<Customer>(`/api/customer-service/customers/${customer.id}`).subscribe({next:r=>{this.selectedCustomer.set(r);this.customerDetailsLoading.set(false);},error:()=>{this.directoryError.set('Impossible de charger la fiche client.');this.customerDetailsLoading.set(false);}});}
  showAccount(account:BankAccount){this.accountDetailsLoading.set(true);this.selectedAccount.set(null);this.directoryError.set('');this.http.get<BankAccount>(`/api/ebank-service/accounts/${account.id}`).subscribe({next:r=>{this.selectedAccount.set(r);this.accountDetailsLoading.set(false);},error:()=>{this.directoryError.set('Impossible de charger le détail du compte.');this.accountDetailsLoading.set(false);}});}
  closeDetails(){this.selectedCustomer.set(null);this.selectedAccount.set(null);this.customerDetailsLoading.set(false);this.accountDetailsLoading.set(false);}
  login(){keycloak.login();} logout(){keycloak.logout({redirectUri:location.origin});}
  submit(){if(this.submitting())return;this.submitting.set(true);this.error.set('');this.confirmation.set('');this.http.post<Credit>('/api/credit-service/api/credit-applications',{amount:this.amount,durationMonths:this.duration}).pipe(finalize(()=>this.submitting.set(false))).subscribe({next:r=>{this.confirmation.set(r.reference);this.loadMine();},error:()=>this.error.set('Le dépôt a échoué. Réessayez dans quelques instants.')});}
  loadMine(){this.http.get<Credit[]>('/api/credit-service/api/credit-applications/mine').subscribe({next:r=>this.applications=r,error:()=>this.applications=[]});}
  loadNotices(){this.http.get<Notice[]>('/api/notification-service/api/notifications').subscribe({next:r=>this.notices=r,error:()=>this.notices=[]});}
  createTelegramLink(){this.telegramLinkBusy.set(true);this.telegramLinkError.set('');this.http.post<{code:string}>('/api/credit-service/api/credit-applications/telegram-link',{}).subscribe({next:r=>{this.telegramCode.set(r.code);this.telegramLinkBusy.set(false);},error:()=>{this.telegramLinkError.set('Impossible de générer le code. Réessayez.');this.telegramLinkBusy.set(false);}});}
  loadAdvisor(){const q=`from=${this.from}&to=${this.to}`;this.http.get<any>(`/api/credit-service/api/credit-applications/dashboard?${q}`).subscribe({next:r=>this.dashboard=r});this.http.get<Credit[]>(`/api/credit-service/api/credit-applications?${q}`).subscribe({next:r=>this.applications=r});}
  decide(item:Credit,decision:'ACCEPTED'|'REFUSED'){const reason=window.prompt(`Motif de la décision pour ${item.reference}`);if(!reason?.trim())return;this.http.post(`/api/credit-service/api/credit-applications/${item.reference}/decision`,{decision,reason}).subscribe({next:()=>this.loadAdvisor()});}
  label(status:string){return ({PENDING:'En attente',ACCEPTED:'Acceptée',REFUSED:'Refusée'} as Record<string,string>)[status]||status;}
}
