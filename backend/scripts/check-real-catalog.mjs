import fs from 'node:fs';
import path from 'node:path';
import crypto from 'node:crypto';
import { spawnSync } from 'node:child_process';
import assert from 'node:assert/strict';

const root=path.resolve(import.meta.dirname,'../..');
const pack=path.join(root,'output/catalog-200');
const database=process.env.CATALOG_VALIDATION_DATABASE;
if (!/^soleva_catalog_validation_\d{8}$/.test(database ?? '')) throw new Error('Use a separately created catalog validation database, never soleva.');
const cli=process.env.MARIADB_CLIENT || 'C:/Program Files/MariaDB 12.2/bin/mariadb.exe';
function run(sql) {
  const result=spawnSync(cli,['--protocol=tcp','--host=127.0.0.1','--port=3306','--user=root','--default-character-set=utf8mb4','--batch','--raw','--skip-column-names','--database='+database],
    {input:sql,encoding:'utf8',maxBuffer:32*1024*1024,env:process.env});
  if(result.status!==0) throw new Error(result.stderr || 'Database validation failed');
  return result.stdout.trim();
}
const load=file=>run(fs.readFileSync(path.join(pack,file),'utf8'));
assert.equal(run('SELECT DATABASE();'),database);
const schema=fs.readFileSync(path.join(root,'backend/target/real-catalog-source/schema.sql'),'utf8');
assert.ok(!/^\s*(USE\s|CREATE DATABASE|DROP DATABASE)/im.test(schema));
if(run('SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE();')==='0') run(schema);
else assert.equal(run('SELECT (SELECT COUNT(*) FROM products)+(SELECT COUNT(*) FROM product_variants)+(SELECT COUNT(*) FROM categories);'),'0','Validation database must be empty before the test');
const manifest=JSON.parse(fs.readFileSync(path.join(pack,'catalog.json'),'utf8'));
assert.equal(manifest.products.length,200);
assert.equal(new Set(manifest.products.map(p=>p.model)).size,200);
const colorways=manifest.products.flatMap(p=>p.colorways);
const variants=colorways.flatMap(c=>c.variants);
assert.equal(new Set(variants.map(v=>v.sku)).size,variants.length);
assert.equal(new Set(colorways.map(c=>c.image.sha256)).size,colorways.length);
for(const c of colorways) {
  const bytes=fs.readFileSync(path.join(pack,'media',c.image.key));
  assert.equal(crypto.createHash('sha256').update(bytes).digest('hex'),c.image.sha256);
  assert.ok(c.variants.some(v=>v.sourceImageId===c.sourceImageId));
  assert.ok(c.variants.every(v=>Number(v.price)>0));
}
const counts=()=>run("SELECT (SELECT COUNT(*) FROM products),(SELECT COUNT(*) FROM product_variants),(SELECT COUNT(*) FROM product_images),(SELECT COALESCE(SUM(stock_quantity),0) FROM product_variants);");
load('01_import_catalog.sql');
const first=counts();
assert.equal(first,`200\t${variants.length}\t${colorways.length}\t0`);
load('01_import_catalog.sql');
assert.equal(counts(),first,'Importing twice must not duplicate products, variants or images');
assert.equal(run('SELECT COUNT(*) FROM product_variants v LEFT JOIN product_images i ON i.product_id=v.product_id AND i.color_id=v.color_id WHERE i.id IS NULL;'),'0');
assert.equal(run('SELECT COUNT(*) FROM (SELECT product_id,color_id,size_id,COUNT(*) n FROM product_variants GROUP BY product_id,color_id,size_id HAVING n>1) x;'),'0');
const available=variants.filter(v=>v.sourceAvailable).length;
load('02_demo_stock.sql');
assert.equal(run('SELECT SUM(stock_quantity) FROM product_variants;'),String(available*5));
load('02_demo_stock.sql');
assert.equal(run('SELECT SUM(stock_quantity) FROM product_variants;'),String(available*5));
assert.equal(run('SELECT COUNT(*) FROM inventory_movements;'),String(available));
const one=run('SELECT id FROM product_variants WHERE stock_quantity>0 ORDER BY id LIMIT 1;');
run(`START TRANSACTION; UPDATE product_variants SET stock_quantity=stock_quantity-1 WHERE id=${one}; INSERT INTO inventory_movements(variant_id,delta_quantity,reason,operation_key) VALUES(${one},-1,'ADJUSTMENT','catalog-validation-adjustment'); COMMIT;`);
load('02_demo_stock.sql');
assert.equal(run(`SELECT stock_quantity FROM product_variants WHERE id=${one};`),'4','Running demo initialization again must not overwrite later stock changes');
assert.equal(run('SELECT COUNT(*) FROM product_variants v WHERE v.stock_quantity<>(SELECT COALESCE(SUM(delta_quantity),0) FROM inventory_movements m WHERE m.variant_id=v.id);'),'0');
load('03_hide_old_placeholder_products.sql');
assert.equal(run("SELECT COUNT(*) FROM products WHERE lifecycle_status='ACTIVE';"),'200');
const report={checkedAt:new Date().toISOString(),validationDatabase:database,products:200,colorways:colorways.length,variants:variants.length,
  uniqueImageHashes:colorways.length,localStockAfterMainImport:0,demoAvailableVariants:available,checks:{repeatImport:true,colorImageCoverage:true,noDuplicateVariants:true,
    repeatDemoInitialization:true,preservesLaterStockChanges:true,inventoryLedgerReconciles:true,sourceImageAssociations:true,imageFilesHashVerified:true},
  actualApplicationDatabaseModified:false};
fs.writeFileSync(path.join(pack,'verification.json'),JSON.stringify(report,null,2));
console.log(JSON.stringify(report,null,2));
