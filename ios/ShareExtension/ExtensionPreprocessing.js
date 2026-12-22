/* Safari runs this in the already-open page. Read only; no fetch or page mutation. */
var ExtensionPreprocessingJS = (function () {
  "use strict";
  // UTF-16 units, kept in sync with WillItFitCore/SizeText.swift (checked by the node test).
  var maxSizeTextLength = 200000;
  var labels = /\b(dimensions?|measurements?|overall|width|depth|height|length|size|largeur|profondeur|hauteur|longueur|taille|cotes?|mesures?|hors\s+tout|encombrement)\b/i;
  var units = /[0-9]\s*(?:cm|mm|m|inches|inch|in|ft|feet|pouces?|centimètres?|millimètres?)\b|[0-9]\s*["″”'′]/i;
  var chain = /[0-9]\s*[a-z]?\s*[x×✕*]\s*[a-z]?\s*[0-9]/i;
  var lettered = /\b[wdhlp]\s*[:=]?\s*[0-9]/i;

  function bounded(text, limit) {
    text = String(text || "");
    if (text.length <= limit) return text;
    var head = text.slice(0, limit - 2);
    var line = head.lastIndexOf("\n");
    if (line > 0) return head.slice(0, line);
    // Same dangling-run protection as the Swift parser for an oversized single line.
    var space = head.lastIndexOf(" ");
    return head.slice(0, space > 0 ? space : head.length) + " x";
  }

  function pickLines(text) {
    var lines = String(text || "").split(/\r?\n/).map(function (line) { return line.trim(); });
    var result = [];
    var length = 0;
    var follow = 0;
    for (var i = 0; i < lines.length; i++) {
      var line = lines[i];
      if (!line) continue;
      var labelled = labels.test(line) || lettered.test(line);
      // Some spec tables put the label and its value on separate rendered lines.
      var valueAfterLabel = follow > 0 && /^[0-9][0-9.,/\s"″”'′-]*(?:cm|mm|m|in|inch|inches|ft)?$/i.test(line);
      var keep = labelled || units.test(line) || chain.test(line) || valueAfterLabel;
      follow = labelled ? 2 : Math.max(0, follow - 1);
      if (!keep) continue;
      if (length + line.length + (result.length ? 1 : 0) > maxSizeTextLength) break;
      result.push(line);
      length += line.length + (result.length > 1 ? 1 : 0);
    }
    return result.join("\n");
  }

  function productLines(document) {
    var result = [];
    var length = 0;
    var unitCodes = { CMT: "cm", MMT: "mm", MTR: "m", INH: "in", FOT: "ft" };
    function measure(value) {
      if (typeof value === "string" || typeof value === "number") return String(value);
      if (!value || typeof value !== "object") return "";
      var unit = value.unitText || unitCodes[value.unitCode] || "";
      return measure(value.value) + (unit ? " " + unit : "");
    }
    function add(label, value) {
      if (Array.isArray(value)) { value.forEach(function (v) { add(label, v); }); return; }
      var text = measure(value);
      if (!text.trim()) return;
      var line = label + ": " + text.replace(/[\r\n]+/g, " ");
      if (length + line.length + 1 > maxSizeTextLength) return;
      result.push(line);
      length += line.length + 1;
    }
    function visit(node) {
      if (!node || typeof node !== "object") return;
      if (Array.isArray(node)) { node.forEach(visit); return; }
      var types = [].concat(node["@type"] || []);
      if (types.some(function (t) { return /(^|[/#])Product$/.test(t); })) {
        ["width", "depth", "height", "size"].forEach(function (key) { add(key, node[key]); });
        [].concat(node.additionalProperty || []).forEach(function (p) {
          if (!p || typeof p !== "object") return;
          var label = p.name || p.propertyID || "";
          if (labels.test(label)) add(label, p);
        });
      }
      Object.keys(node).forEach(function (key) { visit(node[key]); });
    }
    var scripts = document.querySelectorAll('script[type="application/ld+json"]');
    for (var i = 0; i < scripts.length; i++) {
      // Bad or unrelated JSON-LD must never prevent the visible-text fallback.
      try { visit(JSON.parse(scripts[i].textContent)); } catch (_) { /* ignore malformed metadata */ }
    }
    return result.join("\n");
  }

  return {
    run: function (args) {
      var metadata = "";
      var visible = "";
      var selection = "";
      try { selection = String(window.getSelection() || ""); } catch (_) { /* no selection */ }
      try { metadata = productLines(document); } catch (_) { /* fall back to rendered text */ }
      try { visible = pickLines(document.body ? document.body.innerText : ""); } catch (_) { /* no body */ }
      args.completionFunction({
        title: String(document.title || "").slice(0, 512),
        url: String(document.URL || "").slice(0, 4096),
        selection: bounded(selection, maxSizeTextLength),
        text: bounded(metadata + (metadata && visible ? "\n" : "") + visible, maxSizeTextLength)
      });
    }
  };
})();
