const DAY=86400000;
const numberText=s=>s.replace(/[۰-۹]/g,c=>c.charCodeAt(0)-1776).replace(/[٠-٩]/g,c=>c.charCodeAt(0)-1632);
const cleanPhone=s=>numberText(s).replace(/[\s()-]/g,'');
const validPhone=s=>typeof s==='string'&&(!s||/^[+]?[0-9]{7,15}$/.test(s));
const identifier=()=>Date.now().toString(36)+'-'+Math.random().toString(36).slice(2);
const countDay=()=>Math.floor(Date.now()/DAY);
let trash=[],today=countDay();
function debtDays(p,now=Date.now()){
 let n=0,start=null;
 for(const t of p.log){
  n+=t.value;
  if(n<=0)start=null;
  else if(start===null)start=t.at;
 }
 return start===null?0:Math.max(0,Math.floor((now-start)/DAY));
}
function refreshDay(){
 if(current<0&&!shade.firstChild&&!query&&today!==countDay()){today=countDay();render()}
}
function parseData(raw){
 const input=JSON.parse(raw), legacy=Array.isArray(input);
 if(!legacy&&input.version!==2)throw Error();
 const rows=legacy?input:input.book;
 if(!valid(rows))throw Error();
 const ids=new Set();
 function person(p){
  const id=legacy?identifier():p.id;
  if(typeof id!=='string'||!/^[a-z0-9-]{1,64}$/.test(id)||ids.has(id))throw Error();
  ids.add(id);
  const phone=p.phone==null?'':p.phone;
  if(!validPhone(phone))throw Error();
  return {name:p.name,phone,id,created:p.created,log:p.log};
 }
 const accounts=rows.map(person);
 if(!legacy&&!Array.isArray(input.trash))throw Error();
 const bin=legacy?[]:input.trash.filter(item=>{
  if(!Number.isSafeInteger(item.removed)||item.removed<0)throw Error();
  return item.removed>Date.now()-30*DAY;
 }).map(item=>{
  if(item.person){
   if(!valid([item.person]))throw Error();
   return {person:person(item.person),removed:item.removed};
  }
  if(!ids.has(item.owner)&&!input.trash.some(x=>x.person&&x.person.id===item.owner))throw Error();
  if(typeof item.owner!=='string'||typeof item.name!=='string'||!valid([{name:item.name,log:[item.tx]}]))throw Error();
  return {owner:item.owner,name:item.name,tx:item.tx,removed:item.removed};
 });
 return {book:accounts,trash:bin,expired:!legacy&&bin.length!==input.trash.length};
}
function binPage(){
 trash=trash.filter(x=>x.removed>Date.now()-30*DAY);
 const rows=trash.map((x,i)=>{
  const name=x.person?x.person.name:(book.find(p=>p.id===x.owner)||x).name;
  const info=x.person?'حساب مشتری · '+statusText(balance(x.person)):
   (x.tx.value>0?'هزینه':'پرداخت')+' · '+money(Math.abs(x.tx.value))+' · '+date.format(x.tx.at)+' '+esc(x.tx.note);
  return `<button type="button" class="row" onclick="undelete(${i})"><span class="fill">${esc(name)}<small>${info}</small><small>${num(Math.ceil((x.removed+30*DAY-Date.now())/DAY))} روز تا حذف</small></span><span class="credit">بازیابی</span></button>`;
 }).join('');
 sheet('سطل زباله',rows||'<p>سطل زباله خالی است.</p>');
}
function undelete(i){
 const x=trash[i],next=book.slice();
 if(!x||x.removed<=Date.now()-30*DAY)return binPage();
 if(x.person){
  if(next.some(p=>key(p.name)===key(x.person.name)))return error('ابتدا نام مشتری هم‌نام را تغییر بده.');
  next.push(x.person);
 }else{
  const k=next.findIndex(p=>p.id===x.owner);
  if(k<0)return error('اول حساب مشتری را از سطل زباله برگردان.');
  next[k]=Object.assign({},next[k],{log:next[k].log.concat(x.tx).sort((a,b)=>a.at-b.at)});
 }
 filter=0;query='';
 commit(next,-1,trash.filter((_,j)=>i!==j));
}
function dailyPage(){
 const names=JSON.parse(Phone.copies());
 sheet('پشتیبان‌های روزانه','<p>۱۴ نسخهٔ اخیر روی همین گوشی می‌ماند. حذف برنامه این نسخه‌ها را هم پاک می‌کند. یک نسخهٔ جدا هم بیرون برنامه نگه دار.</p>'+
 (names.map((name,i)=>`<button class="ghost" type="button" id="copy${i}">${name==='previous.json'?'قبل از آخرین بازیابی':new Intl.DateTimeFormat('fa-IR-u-ca-persian',{day:'numeric',month:'long',year:'numeric'}).format(new Date(name.slice(0,10)+'T12:00:00'))}</button>`).join('')||'<p>بعد از اولین ثبت، نسخهٔ روزانه ساخته می‌شود.</p>'));
 names.forEach((name,i)=>$('#copy'+i).onclick=()=>restore(Phone.snapshot(name)));
}
function statement(p,short){
 let rows=p.log,opening=0;
 if(short&&rows.length>10){
  opening=balance({log:rows.slice(0,-10)});rows=rows.slice(-10);
 }
 return ['دفتر حساب کافه · '+p.name,'صورت‌حساب تا '+date.format(Date.now()),
  ...(short&&p.log.length>10?['مانده قبلی · '+statusText(opening)]:[]),
  ...rows.map(t=>date.format(t.at)+' | '+(t.value>0?'افزایش بدهی':'پرداخت مشتری')+' · '+money(Math.abs(t.value))+(t.note?' · '+t.note:'')),
  'مانده نهایی · '+statusText(balance(p))].join('\n');
}
function sharePage(short=true){
 const p=book[current],text=statement(p,short);
 sheet('صورت‌حساب مشتری',(p.log.length>10?`<button class="ghost" type="button" onclick="sharePage(${!short})">${short?'نمایش همهٔ تراکنش‌ها':'فقط ۱۰ تراکنش اخیر'}</button>`:'')+
 '<pre>'+esc(text)+'</pre><small>گیرنده را در برنامهٔ مقصد انتخاب و تأیید کن.</small><nav><button type="button" class="telegram" id="tg">تلگرام</button><button type="button" class="primary" id="wa">واتساپ</button></nav><button type="button" class="ghost" id="other">اشتراک‌گذاری</button>');
 for(const [id,app] of [['tg','telegram'],['wa','whatsapp'],['other','share']])$('#'+id).onclick=()=>Phone.message(app,'',text);
}
function remind(){
 const p=book[current];
 if(!p.phone)return customer();
 const text='سلام '+p.name+' عزیز، مانده حساب شما در کافه '+money(balance(p))+' است. ممنون می‌شویم برای تسویه اقدام کنید. اگر پرداخت کرده‌اید لطفاً اطلاع دهید.';
 sheet('یادآوری پرداخت','<b dir="ltr">'+p.phone+'</b><pre>'+esc(text)+'</pre><small>ارسال نهایی در برنامهٔ پیامک انجام می‌شود.</small>','باز کردن پیامک',()=>Phone.message('sms',p.phone,text));
}
function theme(){
 const dark=document.body.classList.toggle('dark');
 Phone.theme(dark);
 $('#night').textContent=dark?'حالت روشن':'حالت تاریک';
}
