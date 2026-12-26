// Ponto 9: o kit.html em PDF (A4), para imprimir ou mandar.
//     node pdf.js <kit.html> <kit.pdf>
const path = require('path');
const { chromium } = require('playwright');

(async () => {
  const [entrada, saida] = process.argv.slice(2);
  const browser = await chromium.launch();
  const page = await browser.newPage();
  await page.goto('file://' + path.resolve(entrada));
  await page.pdf({ path: saida, format: 'A4', margin: { top: '18mm', bottom: '18mm', left: '16mm', right: '16mm' } });
  await browser.close();
})();
