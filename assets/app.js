'use strict';
const $=s=>document.querySelector(s), main=$('main'), shade=$('#shade');
const paths={
 cup:'M3 9h14v5a6 6 0 0 1-6 6H9a6 6 0 0 1-6-6z M17 10h2a3 3 0 0 1 0 6h-2M7 6c2-2-2-2 0-4M12 6c2-2-2-2 0-4M2 22h18',
 plus:'M5 12h14M12 5v14',minus:'M5 12h14',close:'M6 6l12 12M6 18L18 6',
 back:'M5 12h14m-7-7 7 7-7 7',left:'M15 5l-7 7 7 7',
 search:'M17 10a7 7 0 1 1-14 0 7 7 0 1 1 14 0M15 15l6 6',
 menu:'M4 6h16M4 12h16M4 18h16',edit:'M4 16L17 3l4 4L8 20l-5 1zM14 6l4 4',
 check:'M4 12l5 5L20 6'
};
const icon=k=>'<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round"><path d="'+paths[k]+'"/></svg>';
const esc=s=>s.replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;').replace(/"/g,'&quot;');
const fmt=new Intl.NumberFormat('fa-IR'), num=n=>fmt.format(n), money=n=>num(n)+' تومان';
const date=new Intl.DateTimeFormat('fa-IR-u-ca-persian',{day:'numeric',month:'long',year:'numeric',hour:'2-digit',minute:'2-digit',hour12:false});
const key=s=>s.trim().replace(/ي/g,'ی').replace(/ك/g,'ک').replace(/[\s\u200c]+/g,' ').toLowerCase();
const balance=p=>p.log.reduce((n,t)=>n+t.value,0);
let sort=Phone.sortMode(), filter=0;
const modes=['مبلغ ↓','مبلغ ↑','الف تا ی','ی تا الف','جدیدترین','قدیمی‌ترین'];
const last=p=>p.log.length?p.log[p.log.length-1].at:(p.created||0);
function compare(a,b){
 const alpha=key(a.p.name).localeCompare(key(b.p.name),'fa');
 return [b.n-a.n,a.n-b.n,alpha,-alpha,last(b.p)-last(a.p),last(a.p)-last(b.p)][sort]||alpha;
}
const statusText=n=>n===0?'تسویه شده':money(Math.abs(n))+(n>0?' بدهکار':' بستانکار');
const total=(data,sign)=>data.reduce((sum,p)=>sum+Math.max(0,sign*balance(p)),0);
let book=[],current=-1,query='',locked=false;
function valid(data){
 if(!Array.isArray(data))return false;
 let total=0,names=new Set();
 for(const p of data){
  if(!p||typeof p.name!=='string'||!key(p.name)||names.has(key(p.name))||p.name.length>48||!Array.isArray(p.log))return false;
  if(p.created!=null&&!Number.isSafeInteger(p.created))return false;
  names.add(key(p.name));
  let n=0;
  for(const t of p.log){
   if(!t||!Number.isSafeInteger(t.value)||!t.value||Math.abs(t.value)>=1e12||typeof t.note!=='string'||t.note.length>120||!Number.isSafeInteger(t.at)||t.at<0||t.at>8640000000000000)return false;
   n+=t.value;
   if(Math.abs(n)>=1e12)return false;
  }
  total+=Math.abs(n);
 }
 return Number.isSafeInteger(total);
}
function commit(next,destination=current){
 if(!valid(next))return error('مانده از محدودهٔ مجاز خارج می‌شود.');
 if(!Phone.save(JSON.stringify(next)))return error('ذخیره نشد. فضای خالی گوشی را بررسی کن.');
 book=next;current=destination;locked=false;closeSheet();render();return true;
}
function render(){
 window.scrollTo(0,0);
 if(current>=0)return profile();
 const due=book.map(balance).filter(n=>n>0);
 main.innerHTML=`<header><h1 class="fill">دفتر حساب کافه</h1><button aria-label="تنظیمات و پشتیبان‌گیری" onclick="backup()">${icon('menu')}</button></header>
 <div class="hero">${icon('cup')}<small>مجموع طلب‌ها</small><p><b>${num(due.reduce((a,b)=>a+b,0))}</b> تومان</p><small>${due.length?num(due.length)+' مشتری بدهکار':'مشتری بدهکار نداری'}</small><div class="credits">بستانکاری مشتری‌ها <strong>${money(total(book,-1))}</strong></div></div>
 ${book.length?'<div class="search">'+icon('search')+'<input type="search" placeholder="جست‌وجوی مشتری" oninput="query=this.value;list()" value="'+esc(query)+'"></div>':''}
 <div class="line"><h2>مشتری‌ها</h2><small>${num(book.length)} نفر</small></div>${book.length?`<div class="tools">
<select aria-label="نوع حساب" onchange="filter=+this.value;list()">${['همه حساب‌ها','بدهکاران','بستانکاران','تسویه شده'].map((m,i)=>`<option value="${i}" ${filter===i?'selected':''}>${m}</option>`).join('')}</select>
<select aria-label="مرتب‌سازی" onchange="sort=+this.value;Phone.setSort(sort);list()">${modes.map((m,i)=>`<option value="${i}" ${sort===i?'selected':''}>${i<2?'مبلغ '+(i?'کم به زیاد':'زیاد به کم'):i<4?m:'تاریخ · '+m}</option>`).join('')}</select></div>`:''}<div id="list"></div>
 <footer><button class="primary" onclick="customer()">${icon('plus')}افزودن مشتری</button></footer>`;
 list();
}
function list(){
 $('#list').innerHTML=book.map((p,i)=>({p,i,n:balance(p)})).filter(x=>key(x.p.name).includes(key(query)))
 .filter(x=>[true,x.n>0,x.n<0,x.n===0][filter]).sort(compare)
 .map(({p,i,n})=>`<button class="row" onclick="current=${i};render()"><span class="badge ${n>0?'':'green'}">${esc(Array.from(p.name)[0])}</span><span class="fill">${esc(p.name)}</span>${n?'<span class="amount '+(n<0?'credit':'')+'">'+num(Math.abs(n))+'<small>تومان · '+(n>0?'بدهکار':'بستانکار')+'</small></span>':'<small>تسویه شده</small>'}${icon('left')}</button>`).join('')
 ||`<div class="empty">${icon('cup')}<h2>${book.length?'مشتری پیدا نشد':'اولین مشتری را اضافه کن'}</h2><small>${book.length?'نام یا فیلتر حساب را تغییر بده.':'برای شروع فقط یک اسم لازم است.'}</small></div>`;
}
function profile(){
 const p=book[current],n=balance(p);
 main.innerHTML=`<header><button aria-label="بازگشت" onclick="goBack()">${icon('back')}</button><h1 class="fill">${esc(p.name)}</h1><button aria-label="ویرایش نام" onclick="customer()">${icon('edit')}</button></header>
 <div class="hero"><small>${n<0?'بستانکاری مشتری':'مانده بدهی'}</small><p><b>${num(Math.abs(n))}</b> تومان</p></div>
 <nav><button class="plus" onclick="change(1)">${icon('plus')}${n<0?'ثبت سفارش':'افزایش بدهی'}</button><button class="primary" onclick="change(-1)">${icon('minus')}${n>0?'کاهش بدهی':'ثبت بستانکاری'}</button></nav>
 <button class="ghost" onclick="settle()" ${n?'':'disabled'}>${icon('check')}${n<0?'بازپرداخت کل اعتبار':n?'تسویه کامل':'تسویه شده'}</button>
 <div class="line"><h2>ریز حساب</h2><small>${num(p.log.length)} تراکنش</small></div>
 ${p.log.slice().reverse().map((t,j)=>`<button class="row" onclick="change(${Math.sign(t.value)},${p.log.length-1-j})">
 <span class="badge ${t.value<0?'green':''}">${icon(t.value>0?'plus':'minus')}</span>
 <span class="fill">${esc(t.note)||(t.value>0?'هزینه مشتری':'پرداخت مشتری')}<small>${date.format(t.at)}</small></span><span class="amount" style="color:var(--${t.value>0?'c':'g'})">${num(Math.abs(t.value))}<small>تومان</small></span>${icon('edit')}</button>`).join('')||'<div class="empty">'+icon('cup')+'<p>هنوز تراکنشی ثبت نشده</p></div>'}
 <button class="danger" onclick="removeCustomer()">حذف مشتری</button>`;
}
function removeCustomer(){
 const p=book[current];
 sheet('حذف مشتری',`<p><b>${esc(p.name)}</b> · ${statusText(balance(p))}</p><p>حساب و تمام ${num(p.log.length)} تراکنش این مشتری برای همیشه حذف می‌شود.</p>`,'حذف قطعی حساب',()=>{
  if(commit(book.filter((_,i)=>i!==current),-1)){query='';filter=0;render()}
 });
 $('form button').className='plus';
 $('form').insertAdjacentHTML('beforeend','<button type="button" class="ghost" onclick="closeSheet()">انصراف</button>');
}
function closeSheet(){shade.innerHTML=''}
function goBack(){
 if(shade.firstChild)closeSheet();
 else if(current>=0){current=-1;render()}
 else if(query){query='';render()}
 else return false;
 return true;
}
shade.onclick=e=>{if(e.target===shade)closeSheet()};
function sheet(title,body,action,callback){
 shade.innerHTML=`<section><header><h2 class="fill">${title}</h2><button aria-label="بستن" onclick="closeSheet()">${icon('close')}</button></header><form>${body}<div id="error" role="alert"></div>${action?'<button class="primary">'+action+'</button>':''}</form></section>`;
 $('form').onsubmit=e=>{e.preventDefault();if(callback)callback()};
 const input=$('section input');if(input){input.focus();input.select()}
}
function error(msg){$('#error').textContent=msg}
function customer(){
 const edit=current>=0;
 sheet(edit?'ویرایش نام':'مشتری جدید','<label>نام مشتری<input id="name" maxlength="48" placeholder="مثلاً رضا" value="'+esc(edit?book[current].name:query)+'"></label>',edit?'ذخیره نام':'افزودن و باز کردن حساب',()=>{
  let name=$('#name').value.trim();
  if(!key(name))return error('نام را وارد کن.');
  if(book.some((p,i)=>i!==current&&key(p.name)===key(name)))return error('این اسم قبلاً ثبت شده. یک نشانه به اسم اضافه کن.');
  const next=book.slice(),i=edit?current:next.length;
  next[i]={name,created:edit?book[i].created:Date.now(),log:edit?book[i].log:[]};
  if(commit(next,i)){query='';filter=0}
 });
}
function record(t,i){
 const next=book.slice(),p=book[current],log=p.log.slice();
 if(i==null)log.push(t);else if(t)log[i]=t;else log.splice(i,1);
 next[current]=Object.assign({},p,{log});

 commit(next);
}
function change(sign,i){
 const p=book[current],old=p.log[i],base=balance(p)-(old?old.value:0);
 const title=sign>0?'ثبت هزینه':base>0?'کاهش بدهی':'ثبت بستانکاری';
 let amount=0;
 sheet((old?'ویرایش · ':'')+title,`
 <label>مبلغ به تومان<input inputmode="numeric" id="sum" autocomplete="off" placeholder="۰" value="${old?num(Math.abs(old.value)):''}"></label>
 <label>توضیح اختیاری<input id="note" maxlength="120" value="${old?esc(old.note):''}" placeholder="${sign>0?'مثلاً دو لاته':'مثلاً کارت به کارت'}"></label>
 <p id="preview"></p>`,old?'ذخیره تغییرات':'ثبت مبلغ',()=>{
  if(!amount)return error('مبلغ معتبر وارد کن.');
  record({value:sign*amount,note:$('#note').value.trim(),at:old?old.at:Date.now()},i);
 });
 const input=$('#sum');
 function preview(){
  const raw=input.value.replace(/[۰-۹]/g,c=>c.charCodeAt(0)-1776).replace(/[٠-٩]/g,c=>c.charCodeAt(0)-1632).replace(/[,٬]/g,'');
  amount=/^[0-9]{1,12}$/.test(raw)?Number(raw):0;
  if(amount&&input.value!==num(amount))input.value=num(amount);
  const n=base+sign*amount;
  $('#preview').textContent='مانده جدید · '+statusText(n);
  error(raw&&!amount?'مبلغ باید عددی مثبت و حداکثر ۱۲ رقمی باشد.':'');
 }
 input.oninput=preview;preview();
 if(old){
  $('section').insertAdjacentHTML('beforeend','<button class="bare" id="remove">حذف تراکنش</button>');
  $('#remove').onclick=()=>sheet('حذف تراکنش',title+' به مبلغ '+money(Math.abs(old.value))+' حذف شود؟','تأیید حذف',()=>record(null,i));
 }
}
function settle(){
 const p=book[current],n=balance(p);
 const title=n<0?'بازپرداخت اعتبار':'تسویه کامل';
 if(n)sheet(title,(n<0?'بازگرداندن ':'دریافت ')+money(Math.abs(n))+(n<0?' به ':' از ')+esc(p.name)+' ثبت و مانده صفر شود؟','تأیید تسویه',()=>record({value:-n,note:title,at:Date.now()}));
}
function backup(){
 sheet('تنظیمات و پشتیبان‌گیری','<button type="button" class="ghost" onclick="closeSheet();Phone.security()">'+(Phone.hasLock()?'تنظیمات رمز و بیومتریک':'تعیین رمز و بیومتریک')+'</button>'+
 (Phone.hasLock()?'<button type="button" class="primary" onclick="closeSheet();Phone.lockNow()">قفل کردن دفتر</button>':'')+
 '<h2 style="margin-top:20px">نسخه پشتیبان</h2><p>حساب‌ها فقط روی این گوشی هستند. فایل پشتیبان شامل نام‌ها و مبالغ است. آن را در جای امن نگه دار.</p>'+
 (book.length?'<button type="button" class="primary" onclick="Phone.backup(true)">ذخیره نسخه پشتیبان</button><button type="button" class="telegram" onclick="Phone.telegram()">ارسال به تلگرام</button><small>فایل بدون رمز است. برای خودت، «پیام‌های ذخیره‌شده» را انتخاب کن.</small>':'')+
 '<button type="button" class="ghost" onclick="Phone.backup(false)">بازیابی از فایل</button>');
}
function restore(raw){
 try{
  const data=JSON.parse(raw);
  if(!valid(data)||!data.length)throw Error();
  sheet('بازیابی حساب‌ها','<p>'+num(data.length)+' مشتری با مجموع طلب '+money(total(data,1))+' و بستانکاری '+money(total(data,-1))+'</p><p>همه حساب‌های فعلی جایگزین می‌شوند. ادامه می‌دهی؟</p>','تأیید جایگزینی',()=>{filter=0;query='';commit(data,-1)});
 }catch(e){sheet('خطا','فایل پشتیبان معتبر نیست.')}
}
try{
 book=JSON.parse(Phone.load());
 if(!valid(book))throw Error();
 render();
}catch(e){
 book=[];locked=true;
 main.innerHTML='<p>خواندن اطلاعات ممکن نشد. برای جلوگیری از بازنویسی، ثبت غیرفعال شد.</p><button onclick="Phone.backup(false)">بازیابی از فایل</button>';
}
