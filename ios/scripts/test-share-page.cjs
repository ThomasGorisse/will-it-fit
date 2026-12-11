#!/usr/bin/env node
// No dependencies. Run from anywhere: node ios/scripts/test-share-page.cjs
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const { test } = require('node:test');

const source = fs.readFileSync(path.join(__dirname, '../ShareExtension/ExtensionPreprocessing.js'), 'utf8');
const core = fs.readFileSync(path.join(__dirname, '../WillItFitCore/Sources/WillItFitCore/SizeText.swift'), 'utf8');
const budget = Number(core.match(/public let maxSizeTextLength = ([\d_]+)/)[1].replaceAll('_', ''));

function run({ text = '', scripts = [], selection = '', title = 'Sofa', body = true } = {}) {
  let result;
  // Only the read APIs used by Safari preprocessing are provided. Network access is absent.
  const context = vm.createContext({
    document: {
      title, URL: 'https://example.com/product', body: body ? { innerText: text } : null,
      querySelectorAll(selector) {
        assert.equal(selector, 'script[type="application/ld+json"]');
        return scripts.map(textContent => ({ textContent }));
      }
    },
    window: { getSelection: () => ({ toString: () => selection }) }
  });
  vm.runInContext(source, context);
  context.ExtensionPreprocessingJS.run({ completionFunction: value => { result = value; } });
  assert.ok(result);
  assert.ok(result.text.length <= budget);
  assert.ok(result.selection.length <= budget);
  return JSON.parse(JSON.stringify(result));
}

function fixture(name) {
  const html = fs.readFileSync(path.join(__dirname, 'fixtures/share-page', name + '.html'), 'utf8');
  // These small fixtures use one rendered block per line, without styles or entities.
  // This adapter supplies their rendered text; it is deliberately not a browser/HTML parser.
  const body = html.match(/<body>([\s\S]*?)<\/body>/i)[1];
  return run({
    title: html.match(/<title>(.*?)<\/title>/i)[1],
    text: body.replace(/<[^>]+>/g, '').trim(),
    scripts: [...html.matchAll(/<script type="application\/ld\+json">([\s\S]*?)<\/script>/g)].map(m => m[1])
  });
}

test('IKEA-like JSON-LD precedes rendered measurements in page order', () => {
  const page = fixture('ikea');
  assert.equal(page.title, 'Living room sofa');
  assert.equal(page.url, 'https://example.com/product');
  assert.equal(page.selection, '');
  assert.equal(page.text, 'width: 223 cm\ndepth: 98 cm\nheight: 83 cm\nMeasurements\nWidth: 223 cm\nDepth: 98 cm\nHeight: 83 cm');
});

test('Wayfair-like inches and split label/value rows survive bad JSON-LD', () => {
  assert.equal(fixture('wayfair').text, 'Overall\n37"D x 87"W x 33"H\nWidth\n87\nDepth\n37\nHeight\n33');
});

test('French listing keeps dimension lines, drops navigation and sales copy', () => {
  assert.equal(fixture('french').text, 'Dimensions\nLargeur : 223 cm\nProfondeur : 98 cm\nHauteur : 83 cm\nL 223 x P 98 x H 83');
});

test('Product size and additionalProperty, nested graphs, arrays and unit codes', () => {
  const scripts = [JSON.stringify([
    { '@type': 'WebSite', width: '999 cm' },
    { mainEntity: { '@type': 'https://schema.org/Product', size: 'W 210 x D 95 x H 85 cm',
      additionalProperty: [
        { name: 'Largeur', value: 210, unitCode: 'CMT' },
        { name: 'Depth', value: 950, unitCode: 'MMT' },
        { propertyID: 'Height', value: 0.85, unitCode: 'MTR' },
        { name: 'Weight', value: 99, unitText: 'kg' }
      ] } }
  ])];
  assert.equal(run({ scripts }).text, 'size: W 210 x D 95 x H 85 cm\nLargeur: 210 cm\nDepth: 950 mm\nHeight: 0.85 m');
});

test('selection and title are returned separately from conflicting page sizes', () => {
  const page = run({ text: '210 x 95 x 85 cm', selection: '40 x 50 x 60 cm', title: 'Sofa 2026' });
  assert.equal(page.text, '210 x 95 x 85 cm');
  assert.equal(page.selection, '40 x 50 x 60 cm');
  assert.equal(page.title, 'Sofa 2026');
});

test('recognizes units, lettered sizes, headings and unitless dimension chains', () => {
  const text = ['Dimensions', 'Measurements', 'Mesures', 'Hors tout', 'W 210 x D 95 x H 85', '600 x 600 x 850 mm', '3 ft 6 in',
    '35 inches', 'Height: 33 inch', 'Hauteur : 85', '223×98×83cm', '12 cm', '36″', '6\' x 3\' x 2\''].join('\n');
  assert.equal(run({ text }).text, text);
});

test('budgets agree with Swift and truncation never manufactures shorter dimensions', () => {
  assert.equal(Number(source.match(/var maxSizeTextLength = (\d+)/)[1]), budget);
  const line = 'Width: 223 cm\n';
  const page = run({ text: line.repeat(20000), selection: line.repeat(20000) });
  assert.ok(page.text.endsWith('Width: 223 cm'));
  assert.ok(page.selection.endsWith('Width: 223 cm'));
  const huge = run({ selection: '9'.repeat(budget + 100) });
  assert.ok(huge.selection.endsWith(' x'));
  const metadata = JSON.stringify({ '@type': 'Product', width: { value: 223, unitCode: 'CMT' } });
  assert.ok(run({ scripts: [metadata], text: line.repeat(20000) }).text.startsWith('width: 223 cm\n'));
});

test('empty/missing body and malformed or irrelevant metadata return safely', () => {
  assert.equal(run({ body: false, scripts: ['{', '{"@type":"Organization","size":"999 cm"}'] }).text, '');
  assert.equal(run({ text: 'Furniture\nFree delivery\nBuy now' }).text, '');
});
