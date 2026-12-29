/* StradaOS · anuncios de la página web (no de la app).
   Mientras CLIENT esté vacío no se carga nada de Google y los espacios (.ad-slot) quedan invisibles.
   Cuando AdSense apruebe el sitio: poner aquí el ID de editor (ca-pub-…) y el ID del bloque de display
   (SLOT) y, para la prueba de temas, el del bloque con premio en probar/config.js.
   Reglas (Andrés, 12 dic. 2026): la cantidad de SimpMusic, pero nunca junto a los botones de descarga ni
   a los botones importantes. Cada espacio va entre secciones y dice «Publicidad». */
(function () {
  var CLIENT = 'ca-pub-6147538339346917';   // ID de editor de AdSense (cuenta de stradaoslauncher@gmail.com)
  var SLOT = '';            // bloque de display adaptable
  var slots = document.querySelectorAll('.ad-slot');
  if (!CLIENT || !SLOT || !slots.length) return;
  var lang = (document.documentElement.lang || 'es').slice(0, 2);
  var label = {es: 'Publicidad', en: 'Advertisement', pt: 'Publicidade', fr: 'Publicité', it: 'Pubblicità', ar: 'إعلان', tr: 'Reklam', ms: 'Iklan'}[lang] || 'Advertisement';
  // el script de AdSense ya va en el <head> de cada página (verificación del sitio); solo se agrega si falta
  if (!document.querySelector('script[src*="adsbygoogle.js"]')) {
    var s = document.createElement('script');
    s.async = true;
    s.crossOrigin = 'anonymous';
    s.src = 'https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js?client=' + CLIENT;
    document.head.appendChild(s);
  }
  for (var i = 0; i < slots.length; i++) {
    var d = slots[i];
    d.setAttribute('data-label', label);
    d.className += ' on';
    var ins = document.createElement('ins');
    ins.className = 'adsbygoogle';
    ins.style.display = 'block';
    ins.setAttribute('data-ad-client', CLIENT);
    ins.setAttribute('data-ad-slot', SLOT);
    ins.setAttribute('data-ad-format', 'auto');
    ins.setAttribute('data-full-width-responsive', 'true');
    d.appendChild(ins);
    try { (window.adsbygoogle = window.adsbygoogle || []).push({}); } catch (e) { }
  }
})();
