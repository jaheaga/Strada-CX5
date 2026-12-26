/* ---- Panel OBD-II: demostración animada (los temas, el mapa y la navegación están en vivo.js) ---- */
(function(){
var $=function(s){return document.querySelector(s)}, $$=function(s){return Array.prototype.slice.call(document.querySelectorAll(s))};
var reduce=window.matchMedia&&matchMedia('(prefers-reduced-motion: reduce)').matches;
function L(){var l=window.I18N?I18N.lang():'es';return l==='ms'?'es':l==='fr'||l==='tr'?'en':l}
function T(s){return window.I18N?I18N.T(s):s}
/* escala un lienzo de 1024×600 al ancho de su pantalla */
function fitter(screen,stage){function f(){var s=screen.clientWidth/1024;stage.style.transform='scale('+s+')'}addEventListener('resize',f);f();return f}
/* corre solo mientras se ve (ahorra batería en el celular) */
function whenVisible(el,on,off){if(!('IntersectionObserver' in window)){on();return}
 new IntersectionObserver(function(es){es.forEach(function(e){e.isIntersecting?on():off()})},{threshold:.2}).observe(el)}

/* ===== Panel OBD-II: sale encima del tema, los medidores y el gráfico se mueven ===== */
(function(){
 var od=$('#od'),scr=$('#odScreen');if(!od)return;fitter(scr,od);
 var bg=$('#odBg'),bl=$('#odBlur');
 function setBg(){var s='img/tema-aurora-oscuro-'+L()+'.webp';bg.src=bl.src=s}
 document.addEventListener('langchange',setBg);setBg();
 var G={};$$('.od-g').forEach(function(g){G[g.dataset.k]={arc:g.querySelector('.ar'),v:g.querySelector('.v')}});
 var GREEN='#3DDC84',AMBER='#F5B800',RED='#E3262F';
 function num(v,d){return v.toFixed(d).replace('.',',').replace(/\B(?=(\d{3})+(?!\d))/g,'.')}
 function gauge(k,v,min,max,txt,col){var g=G[k],f=Math.max(0,Math.min(1,(v-min)/(max-min)));g.arc.style.strokeDashoffset=(236*(1-f)).toFixed(1);g.arc.style.stroke=col;g.v.textContent=txt}
 var hist=[],N=70,t=0,cool=84,rpm=900,spd=0,tgt=40,timer=null,phase=0,open=false,running=false;
 for(var i=0;i<N;i++)hist.push(84+Math.sin(i/6)*1.5);
 function chart(){var max=112,min=70,w=700,h=120,d='';hist.forEach(function(v,i){var x=i*w/(N-1),y=h-(v-min)/(max-min)*h;d+=(i?'L':'M')+x.toFixed(1)+' '+y.toFixed(1)});
  $('#odLine').setAttribute('d',d);$('#odFill').setAttribute('d',d+'L'+w+' '+h+'L0 '+h+'Z')}
 function step(){t++;
  // refrigerante: sube hasta pasar el aviso (100 °C) y vuelve a lo normal
  var c=t%90;var goal=c<30?88:c<52?103:c<70?95:89;cool+=(goal-cool)*.08+(Math.random()-.5)*.25;
  if(Math.random()<.12)tgt=Math.max(0,Math.min(78,tgt+(Math.random()*44-20)));spd+=(tgt-spd)*.15;
  var r=spd<3?850:900+spd*38+Math.sin(t/3)*180;rpm+=(r-rpm)*.3;
  var volt=14.05+Math.sin(t/7)*.08;
  gauge('cool',cool,40,130,num(cool,0),cool>=106?RED:cool>=100?AMBER:GREEN);
  gauge('volt',volt,10,16,num(volt,1),volt<11.8?RED:volt<12.6||volt>15.2?AMBER:GREEN);
  gauge('rpm',rpm,0,7000,num(rpm,0),rpm>=6000?RED:rpm>=5200?AMBER:GREEN);
  $('#odSpd').textContent=num(spd,0)+' km/h';$('#odLoad').textContent=num(Math.max(12,Math.min(92,18+spd*.6+Math.sin(t/4)*6)),0)+' %';
  $('#odCons').textContent=num(spd<3?0:4.2+Math.sin(t/5)*1.1+(cool>98?.6:0),1)+' L/100 km';
  $('#odCoolBig').textContent=num(cool,0)+' °C';
  hist.push(cool);hist.shift();chart();
  var al=$('#odAlert');if(cool>=100){$('#odAlertT').textContent=T('Refrigerante alto: {} °C').replace('{}',num(cool,0));al.classList.add('on')}else al.classList.remove('on')}
 function cycle(){// abre el panel, lo deja ~13 s y lo cierra: se ve cómo sale encima del tema
  if(!running)return;phase++;
  if(!open){od.classList.add('open');open=true;timer=setTimeout(cycle,13500)}
  else{od.classList.remove('open');open=false;timer=setTimeout(cycle,2600)}}
 var iv=null;
 whenVisible(scr,function(){if(running)return;running=true;if(reduce){od.classList.add('open');step();return}
   iv=setInterval(step,300);timer=setTimeout(cycle,900)},
  function(){running=false;clearInterval(iv);clearTimeout(timer);od.classList.remove('open');open=false});
 step();chart();
})();

})();
