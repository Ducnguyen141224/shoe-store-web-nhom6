import fs from 'node:fs/promises';
import path from 'node:path';
import crypto from 'node:crypto';

const root = path.resolve(import.meta.dirname, '../..');
const cache = path.join(root, 'backend/target/real-catalog-source');
const out = path.join(root, 'output/catalog-200');
const normalize = value => String(value ?? '').normalize('NFD').replace(/\p{M}/gu, '').replaceAll('đ', 'd').replaceAll('Đ', 'D').toLowerCase().trim();
const sourceUrl = page => `https://bitis.com.vn/collections/all/products.json?limit=50&page=${page}`;

async function get(url, retries = 2) {
  for (let attempt = 0; ; attempt++) {
    try {
      const response = await fetch(url, { headers: { 'User-Agent': 'Mozilla/5.0 (educational catalog snapshot)' }, signal: AbortSignal.timeout(30000) });
      if (!response.ok) throw new Error(`HTTP ${response.status}: ${url}`);
      return response;
    } catch (error) {
      if (attempt >= retries) throw error;
      await new Promise(resolve => setTimeout(resolve, (attempt + 1) * 1200));
    }
  }
}

function candidate(p) {
  if (!p.images?.length || !/giay|dep|sandal/.test(normalize(p.product_type))) return null;
  if (/\b(be|tre em|tap di)\b/.test(normalize(p.title))) return null;
  const colorOption = p.options?.find(o => normalize(o.name).includes('mau'));
  const sizeOption = p.options?.find(o => /kich thuoc|size/.test(normalize(o.name)));
  const modelOption = p.options?.find(o => normalize(o.name) === 'ma 9');
  if (!colorOption || !sizeOption || !modelOption) return null;
  const models = [...new Set(p.variants.map(v => v[`option${modelOption.position}`]).filter(Boolean))];
  const colors = [...new Set(p.variants.map(v => v[`option${colorOption.position}`]).filter(Boolean))];
  if (models.length !== 1 || colors.length !== 1) return null;
  const variants = p.variants.filter(v => /^\d{2}(?:\.5)?$/.test(v[`option${sizeOption.position}`]) && Number(v[`option${sizeOption.position}`]) >= 35 && Number(v[`option${sizeOption.position}`]) <= 48 && Number(v.price) > 0);
  if (!variants.length || !variants.some(v => v.available)) return null;
  const prices = [...new Set(variants.map(v => Number(v.price)))];
  if (prices.length !== 1) return null; // The application has one catalog price per product.
  const mappedImages = new Set(variants.map(v => v.image_id).filter(Boolean));
  if (!mappedImages.size || !p.images.some(i => mappedImages.has(i.id))) return null;
  const hasFemale = /\bnu\b/.test(normalize(p.title)), hasMale = /\bnam\b/.test(normalize(p.title));
  const gender = hasFemale && hasMale ? 'UNISEX' : hasFemale ? 'FEMALE' : hasMale ? 'MALE' : 'UNISEX';
  return { source: p, model: models[0], color: colors[0], gender, price: prices[0], variants, sizePosition: sizeOption.position, image: p.images.find(i => mappedImages.has(i.id)) };
}

async function fetchCatalog() {
  await fs.mkdir(cache, { recursive: true });
  let ended = false;
  for (let start = 1; start <= 60 && !ended; start += 3) {
    const pages = await Promise.all(Array.from({ length: 3 }, (_, n) => start + n).map(async page => {
      const file = path.join(cache, `page-${page}.json`);
      let data;
      try { data = JSON.parse(await fs.readFile(file, 'utf8')); }
      catch { data = await (await get(sourceUrl(page))).json(); await fs.writeFile(file, JSON.stringify(data)); }
      return { page, count: data.products?.length ?? 0 };
    }));
    const all = await loadProducts();
    const valid = all.map(candidate).filter(Boolean);
    const models = new Set(valid.map(p => `${p.model}:${p.gender}`));
    const detailedModels = new Set(valid.filter(p => p.source.body_html).map(p => p.model));
    console.log(JSON.stringify({ pages, sourceProducts: all.length, verifiedColorways: valid.length, adultModels: models.size, detailedModels: detailedModels.size }));
    ended = pages.some(p => p.count === 0) || detailedModels.size >= 215;
  }
}

async function loadProducts() {
  const pages = (await fs.readdir(cache)).filter(f => /^page-\d+\.json$/.test(f)).sort((a, b) => Number(a.match(/\d+/)[0]) - Number(b.match(/\d+/)[0]));
  const products = new Map();
  for (const file of pages) for (const product of JSON.parse(await fs.readFile(path.join(cache, file), 'utf8')).products ?? []) products.set(product.id, product);
  return [...products.values()];
}

function plain(html) {
  return String(html ?? '').replace(/<(script|style)\b[^>]*>[\s\S]*?<\/\1>/gi, '')
    .replace(/<\/(p|li|h[1-6]|tr)>|<br\s*\/?>/gi, '\n').replace(/<[^>]*>/g, ' ')
    .replace(/&#x([0-9a-f]+);/gi, (_, n) => String.fromCodePoint(parseInt(n, 16)))
    .replace(/&#(\d+);/g, (_, n) => String.fromCodePoint(Number(n)))
    .replace(/&(nbsp|amp|quot|apos|lt|gt);/g, (_, n) => ({ nbsp: ' ', amp: '&', quot: '"', apos: "'", lt: '<', gt: '>' }[n]))
    .split('\n').map(s => s.replace(/\s+/g, ' ').trim()).filter(Boolean).join('\n');
}

function facts(colorway) {
  const text = plain(colorway.source.body_html);
  const lines = text.split('\n');
  const materialLines = lines.filter(l => /^chat lieu[^:]{0,35}:/u.test(normalize(l))).join(' ');
  const materialSource = normalize(materialLines || lines.slice(0, 2).join(' '));
  const materials = [
    [/vai du/, 'vải dù'], [/vai det/, 'vải dệt'], [/vai canvas|\bcanvas\b/, 'canvas'],
    [/da tong hop|da si|si da|\bsi thun\b/, 'da tổng hợp'], [/da that/, 'da thật'], [/luoi|\bmesh\b/, 'lưới'],
    [/\beva\b/, 'EVA'], [/\btpr\b/, 'TPR'], [/\btpu\b/, 'TPU'], [/\bpu\b/, 'PU'], [/\bpvc\b/, 'PVC'],
    [/\bip\b/, 'IP'], [/cao su/, 'cao su'], [/nhua xop/, 'nhựa xốp']
  ].filter(([pattern]) => pattern.test(materialSource)).map(([, value]) => value);
  const lead = normalize(lines.slice(0, 2).join(' '));
  const traits = [
    ['co thap', 'cổ thấp'], ['co cao', 'cổ cao'], ['toi gian', 'tối giản'], ['thanh lich', 'thanh lịch'],
    ['co dien', 'cổ điển'], ['the thao', 'thể thao'], ['nang dong', 'năng động'], ['mui vuong', 'mũi vuông'], ['quai ngang', 'quai ngang']
  ].filter(([phrase]) => lead.includes(phrase) && !lead.includes('khong ' + phrase)).map(([, value]) => value);
  return { material: materials.length ? [...new Set(materials)].join(', ') : null, traits: [...new Set(traits)].slice(0, 4) };
}

const hash = value => crypto.createHash('sha256').update(value).digest('hex');
const sql = value => value == null ? 'NULL' : typeof value === 'number' ? String(value) : "'" + String(value).replaceAll('\\', '\\\\').replaceAll("'", "''").replaceAll('\u0000', '') + "'";
const uuid = value => { const h = hash(value); return `${h.slice(0, 8)}-${h.slice(8, 12)}-${h.slice(12, 16)}-${h.slice(16, 20)}-${h.slice(20, 32)}`; };
const colorKey = name => 'BT-C-' + hash(normalize(name)).slice(0, 16);
const categoryKey = name => 'BT-CAT-' + hash(normalize(name)).slice(0, 12);
const colorsHex = { 'trang':'#F7F7F5','den':'#17181A','xam':'#777D86','bac':'#BFC4CC','kem':'#E7E2D6','nau':'#795548','do':'#C62828','hong':'#E68BB4','reu':'#64704A','cam':'#EF8A38','tim':'#8A6DA8','xanh la cay':'#4C8A51','xanh la':'#4C8A51','xanh ngoc':'#64B7AC','xanh duong':'#2962B8','xanh':'#447AA8','xanh nhot':'#677F77','vang':'#E1BC42' };
function hex(name) {
  const n = normalize(name).replace(/\s+full$/, '');
  if (colorsHex[n]) return colorsHex[n];
  const base = colorsHex[n.replace(/\s+(lot|dam)$/, '')];
  if (!base) throw new Error(`Unmapped display swatch: ${name}`);
  const rgb = base.slice(1).match(/../g).map(v => parseInt(v, 16));
  return '#' + rgb.map(v => Math.round(n.endsWith('lot') ? v * .6 + 255 * .4 : v * .68).toString(16).padStart(2, '0')).join('').toUpperCase();
}

function imageInfo(bytes) {
  if (bytes.subarray(0, 8).equals(Buffer.from([137,80,78,71,13,10,26,10]))) return { ext:'png', contentType:'image/png', width:bytes.readUInt32BE(16), height:bytes.readUInt32BE(20) };
  if (bytes[0] === 255 && bytes[1] === 216 && bytes.at(-2) === 255 && bytes.at(-1) === 217) {
    for (let p = 2; p + 8 < bytes.length;) {
      if (bytes[p++] !== 255) continue;
      while (bytes[p] === 255) p++;
      const marker = bytes[p++];
      if (marker === 216 || marker === 217 || marker === 1 || (marker >= 208 && marker <= 215)) continue;
      const length = bytes.readUInt16BE(p);
      if (length < 2 || p + length > bytes.length) break;
      if ([192,193,194,195,197,198,199,201,202,203,205,206,207].includes(marker)) return { ext:'jpg', contentType:'image/jpeg', height:bytes.readUInt16BE(p+3), width:bytes.readUInt16BE(p+5) };
      p += length;
    }
  }
  throw new Error('Unsupported or invalid source image');
}

async function mapLimit(items, limit, fn) {
  let next = 0;
  const result = new Array(items.length);
  await Promise.all(Array.from({ length: Math.min(limit, items.length) }, async () => { while (next < items.length) { const i = next++; result[i] = await fn(items[i], i); } }));
  return result;
}

async function build() {
  await fs.mkdir(path.join(out, 'media'), { recursive: true });
  const excludedFile = path.join(cache, 'duplicate-photo-models.json');
  let excluded;
  try { excluded = new Set(JSON.parse(await fs.readFile(excludedFile, 'utf8'))); } catch { excluded = new Set(); }
  const all = (await loadProducts()).map(candidate).filter(Boolean);
  const groups = new Map();
  for (const row of all) {
    if (!row.source.body_html) continue;
    const family = groups.get(row.model) ?? [];
    family.push(row); groups.set(row.model, family);
  }
  const selected = [];
  const usedImageUrls = new Set();
  for (const [model, family] of groups) {
    if (excluded.has(model)) continue;
    const buckets = new Map();
    for (const row of family) { const list = buckets.get(row.price) ?? []; list.push(row); buckets.set(row.price, list); }
    const samePrice = [...buckets.values()].sort((a,b) => b.length-a.length)[0];
    const familySkus = new Set();
    const unique = [...new Map(samePrice.map(row => [normalize(row.color), row])).values()].filter(row => {
      // The source sometimes republishes one physical SKU under two different color labels.
      if (row.variants.some(v => familySkus.has(v.sku))) return false;
      for (const v of row.variants) familySkus.add(v.sku);
      return true;
    });
    if (unique.some(row => usedImageUrls.has(row.image.src))) continue;
    for (const row of unique) usedImageUrls.add(row.image.src);
    const first = unique[0], detail = facts(first);
    const baseTitle = first.source.title.replace(/\s+màu\s+.*$/iu, '').replace(new RegExp('\\s+' + model + '.*$', 'i'), '').trim();
    const name = `${baseTitle} ${model}`;
    if (name.length > 180) continue;
    const genders = new Set(unique.map(row => row.gender));
    const sizes = [...new Set(unique.flatMap(row => row.variants.map(v => v[`option${row.sizePosition}`])))].sort((a,b)=>Number(a)-Number(b));
    const description = `${first.source.product_type} của ${first.source.vendor}, mã mẫu ${model}.`
      + (detail.traits.length ? ` Kiểu dáng được nguồn mô tả: ${detail.traits.join(', ')}.` : '')
      + ` Các màu trong bộ dữ liệu: ${unique.map(row=>row.color).join(', ')}. Kích cỡ nguồn công bố: ${sizes.join(', ')}.`;
    selected.push({ model, code:'BT-'+model, slug:'bitis-'+model.toLowerCase(), name, category:first.source.product_type,
      gender:genders.size===1 ? first.gender : 'UNISEX', price:first.price, description, material:detail.material,
      colorways:unique.map(row=>({ color:row.color, colorCode:colorKey(row.color), sourceProductId:row.source.id,
        sourceUrl:`https://bitis.com.vn/products/${row.source.handle}`, originalImageUrl:row.image.src,
        sourceImageId:row.image.id, variants:row.variants.map(v=>({ sourceVariantId:v.id, sku:v.sku,
          size:v[`option${row.sizePosition}`], sourceAvailable:!!v.available, sourceStockSnapshot:Number(v.inventory_quantity ?? 0),
          sourceImageId:v.image_id, price:Number(v.price) })) })) });
    if (selected.length === 200) break;
  }
  if (selected.length !== 200) throw new Error(`Need 200 distinct models, got ${selected.length}`);
  const colorways = selected.flatMap(p => p.colorways.map(c => ({ product:p, colorway:c })));
  console.log(JSON.stringify({ phase:'selected', products:selected.length, colorways:colorways.length, variants:colorways.reduce((n,c)=>n+c.colorway.variants.length,0) }));
  // Verify all canonical product pages as well as the color-to-image associations returned by the source.
  await mapLimit(colorways, 5, async ({ product, colorway }, i) => {
    const pageFile = path.join(cache, `verified-${colorway.sourceProductId}.json`);
    let probe;
    try { probe = JSON.parse(await fs.readFile(pageFile, 'utf8')); }
    catch {
      const response = await get(colorway.sourceUrl);
      const html = await response.text();
      if (!html.includes(String(colorway.sourceProductId)) || /Không tìm thấy trang<\//iu.test(html)) throw new Error(`Source page mismatch: ${colorway.sourceUrl}`);
      probe = { url:colorway.sourceUrl, status:response.status, verifiedAt:new Date().toISOString() };
      await fs.writeFile(pageFile, JSON.stringify(probe));
    }
    colorway.verifiedAt = probe.verifiedAt;
    const downloadUrl = colorway.originalImageUrl.replace(/\.(jpg|jpeg|png)(\?.*)?$/i, '_grande.$1$2');
    const cacheFile = path.join(cache, `image-${colorway.sourceImageId}.bin`);
    let bytes;
    try { bytes = await fs.readFile(cacheFile); }
    catch { bytes = Buffer.from(await (await get(downloadUrl)).arrayBuffer()); await fs.writeFile(cacheFile, bytes); }
    const info = imageInfo(bytes);
    if (bytes.length > 8 * 1024 * 1024 || info.width * info.height > 25000000) throw new Error('Image exceeds application limits');
    colorway.image = { ...info, key:uuid(colorway.originalImageUrl)+'.'+info.ext, byteSize:bytes.length, sha256:hash(bytes), downloadUrl };
    await fs.writeFile(path.join(out, 'media', colorway.image.key), bytes);
    if ((i+1)%30===0) console.log(JSON.stringify({ phase:'verified', colorways:i+1, total:colorways.length, latest:product.code }));
  });
  const imageOwners = new Map();
  const duplicates = new Set();
  for (const { product, colorway } of colorways) {
    const previous = imageOwners.get(colorway.image.sha256);
    if (previous && previous !== `${product.code}:${normalize(colorway.color)}`) duplicates.add(product.model);
    imageOwners.set(colorway.image.sha256, `${product.code}:${normalize(colorway.color)}`);
  }
  if (duplicates.size) {
    for (const model of duplicates) excluded.add(model);
    await fs.writeFile(excludedFile, JSON.stringify([...excluded]));
    console.log(JSON.stringify({phase:'replacing_duplicate_photo_models', models:[...duplicates]}));
    return build();
  }
  const manifest = { source:'https://bitis.com.vn', sourceCatalog:sourceUrl(1), capturedAt:new Date().toISOString(),
    currency:'VND', count:selected.length, excludedDuplicatePhotoModels:[...excluded], notes:{ localStock:'Zero until explicitly initialized; source stock is a historical supplier snapshot only.',
      swatches:'Hex values are representative UI colors, not manufacturer colorimetry.', price:'Public prices at capture time. Different-priced colorways are excluded from the same-price model group.' }, products:selected };
  await fs.writeFile(path.join(out,'catalog.json'), JSON.stringify(manifest,null,2));
  await writeSql(manifest);
  const csvColumns = ['product_code','name','category','gender','price_vnd','color','size','sku','source_available','source_stock_snapshot','source_url','original_image_url','local_image_key'];
  const csv = [csvColumns, ...colorways.flatMap(({product:p,colorway:c})=>c.variants.map(v=>[p.code,p.name,p.category,p.gender,p.price,c.color,v.size,v.sku,v.sourceAvailable,v.sourceStockSnapshot,c.sourceUrl,c.originalImageUrl,c.image.key]))];
  await fs.writeFile(path.join(out,'products.csv'), '\uFEFF'+csv.map(row=>row.map(v=>'"'+String(v).replaceAll('"','""')+'"').join(',')).join('\r\n'));
  console.log(JSON.stringify({ phase:'complete', output:out, products:selected.length, colorways:colorways.length, images:imageOwners.size,
    variants:csv.length-1, imageBytes:colorways.reduce((n,x)=>n+x.colorway.image.byteSize,0) }));
}

async function writeSql(manifest) {
  const products=manifest.products;
  const colors=[...new Map(products.flatMap(p=>p.colorways.map(c=>[c.colorCode,{code:c.colorCode,name:c.color,hex:hex(c.color)}]))).values()];
  const categories=[...new Set(products.map(p=>p.category))].map(name=>({name,code:categoryKey(name)}));
  const variants=products.flatMap(p=>p.colorways.flatMap(c=>c.variants.map(v=>({product:p.code,color:c.colorCode,...v}))));
  const images=products.flatMap(p=>p.colorways.map((c,i)=>({product:p.code,color:c.colorCode,name:p.name+' - '+c.color,position:i,primary:i===0?1:0,...c.image})));
  const insert=(table,columns,rows)=>`INSERT INTO ${table} (${columns.join(',')}) VALUES\n${rows.map(row=>'('+row.map(sql).join(',')+')').join(',\n')};\n`;
  let text=`-- 200 genuine Biti's model families; captured ${manifest.capturedAt}.\n-- Select the target database in HeidiSQL first. No USE/DROP/DELETE, no old product/order changes.\n-- Local inventory starts at zero. 02_demo_stock.sql is optional TEST inventory.\nSET NAMES utf8mb4;\nSTART TRANSACTION;\n`;
  text+=`CREATE TEMPORARY TABLE rc_categories(code VARCHAR(40),name VARCHAR(140)) ENGINE=InnoDB;\n`;
  text+=insert('rc_categories',['code','name'],categories.map(c=>[c.code,c.name]));
  text+=`INSERT INTO categories(code,slug,name,description,active,display_order) SELECT c.code,LOWER(c.code),c.name,'Danh mục từ catalog chính thức Biti\'\'s',1,100 FROM rc_categories c WHERE NOT EXISTS(SELECT 1 FROM categories x WHERE LOWER(TRIM(x.name))=LOWER(TRIM(c.name)) AND x.active=1) AND NOT EXISTS(SELECT 1 FROM categories x WHERE x.code=c.code);\n`;
  text+=`CREATE TEMPORARY TABLE rc_colors(code VARCHAR(40),name VARCHAR(80),hex_value CHAR(7)) ENGINE=InnoDB;\n`;
  text+=insert('rc_colors',['code','name','hex_value'],colors.map(c=>[c.code,c.name,c.hex]));
  text+=`INSERT INTO colors(code,name,hex_value,active) SELECT c.code,c.name,c.hex_value,1 FROM rc_colors c WHERE NOT EXISTS(SELECT 1 FROM colors x WHERE LOWER(TRIM(x.name))=LOWER(TRIM(c.name)) AND x.active=1) AND NOT EXISTS(SELECT 1 FROM colors x WHERE x.code=c.code);\n`;
  text+=`CREATE TEMPORARY TABLE rc_sizes(label VARCHAR(32)) ENGINE=InnoDB;\n`;
  text+=insert('rc_sizes',['label'],[...new Set(variants.map(v=>v.size))].map(s=>[s]));
  text+=`INSERT INTO sizes(code,label,size_system,sort_order,active) SELECT CONCAT('EU-',s.label),s.label,'EU',CAST(s.label AS DECIMAL(6,2)),1 FROM rc_sizes s WHERE NOT EXISTS(SELECT 1 FROM sizes x WHERE x.size_system='EU' AND x.label=s.label);\n`;
  text+=`CREATE TEMPORARY TABLE rc_products(code VARCHAR(64),slug VARCHAR(180),name VARCHAR(180),category VARCHAR(140),gender VARCHAR(16),price DECIMAL(19,0),description TEXT,material VARCHAR(500)) ENGINE=InnoDB;\n`;
  text+=insert('rc_products',['code','slug','name','category','gender','price','description','material'],products.map(p=>[p.code,p.slug,p.name,p.category,p.gender,p.price,p.description,p.material]));
  text+=`INSERT INTO products(category_id,code,slug,name,description,material,gender,price,lifecycle_status,is_demo,published_at,catalog_revision) SELECT (SELECT MIN(c.id) FROM categories c WHERE LOWER(TRIM(c.name))=LOWER(TRIM(p.category)) AND c.active=1),p.code,p.slug,p.name,p.description,p.material,p.gender,p.price,'ACTIVE',0,CURRENT_TIMESTAMP(6),1 FROM rc_products p WHERE NOT EXISTS(SELECT 1 FROM products x WHERE x.code=p.code OR x.slug=p.slug);\n`;
  text+=`CREATE TEMPORARY TABLE rc_variants(product_code VARCHAR(64),color_code VARCHAR(40),size_label VARCHAR(32),sku VARCHAR(100),source_available TINYINT) ENGINE=InnoDB;\n`;
  text+=insert('rc_variants',['product_code','color_code','size_label','sku','source_available'],variants.map(v=>[v.product,v.color,v.size,v.sku,v.sourceAvailable?1:0]));
  text+=`INSERT INTO product_variants(product_id,color_id,size_id,sku,stock_quantity,stock_initialized,active) SELECT p.id,(SELECT MIN(c.id) FROM colors c WHERE LOWER(TRIM(c.name))=LOWER(TRIM(rc.name)) AND c.active=1),(SELECT MIN(s.id) FROM sizes s WHERE s.size_system='EU' AND s.label=v.size_label),v.sku,0,0,1 FROM rc_variants v JOIN products p ON p.code=v.product_code JOIN rc_colors rc ON rc.code=v.color_code WHERE NOT EXISTS(SELECT 1 FROM product_variants x WHERE x.sku=v.sku) AND NOT EXISTS(SELECT 1 FROM product_variants x JOIN colors c ON c.id=x.color_id JOIN sizes s ON s.id=x.size_id WHERE x.product_id=p.id AND LOWER(TRIM(c.name))=LOWER(TRIM(rc.name)) AND s.size_system='EU' AND s.label=v.size_label);\n`;
  text+=`CREATE TEMPORARY TABLE rc_images(product_code VARCHAR(64),color_code VARCHAR(40),storage_key VARCHAR(512),alt_text VARCHAR(255),position INT,is_primary TINYINT,content_type VARCHAR(100),byte_size BIGINT,width INT,height INT) ENGINE=InnoDB;\n`;
  text+=insert('rc_images',['product_code','color_code','storage_key','alt_text','position','is_primary','content_type','byte_size','width','height'],images.map(i=>[i.product,i.color,i.key,i.name,i.position,i.primary,i.contentType,i.byteSize,i.width,i.height]));
  text+=`INSERT INTO product_images(product_id,color_id,storage_key,media_kind,sprite_index,alt_text,position,is_primary,content_type,byte_size,width,height) SELECT p.id,(SELECT MIN(c.id) FROM colors c WHERE LOWER(TRIM(c.name))=LOWER(TRIM(rc.name)) AND c.active=1),i.storage_key,'FILE',NULL,i.alt_text,i.position,CASE WHEN i.is_primary=1 AND NOT EXISTS(SELECT 1 FROM product_images x WHERE x.product_id=p.id AND x.is_primary=1) THEN 1 ELSE 0 END,i.content_type,i.byte_size,i.width,i.height FROM rc_images i JOIN products p ON p.code=i.product_code JOIN rc_colors rc ON rc.code=i.color_code WHERE NOT EXISTS(SELECT 1 FROM product_images x WHERE x.product_id=p.id AND x.storage_key=i.storage_key) ORDER BY p.id,i.position;\n`;
  text+=`INSERT INTO assistant_catalog_sync_jobs(product_id,revision,pending,force_refresh,next_attempt_at) SELECT p.id,p.catalog_revision,1,1,CURRENT_TIMESTAMP(6) FROM products p JOIN rc_products r ON r.code=p.code ON DUPLICATE KEY UPDATE revision=VALUES(revision),pending=1,force_refresh=1,next_attempt_at=CURRENT_TIMESTAMP(6);\n`;
  text+=`DROP TEMPORARY TABLE rc_images,rc_variants,rc_products,rc_sizes,rc_colors,rc_categories;\nCOMMIT;\n`;
  await fs.writeFile(path.join(out,'01_import_catalog.sql'),text);
  let stock=`-- OPTIONAL: synthetic LOCAL test inventory, NOT the manufacturer's real inventory.\n-- Grants 5 pairs only to uninitialized new variants which were available at the source snapshot.\nSET NAMES utf8mb4;\nSTART TRANSACTION;\nCREATE TEMPORARY TABLE rc_stock(sku VARCHAR(100) PRIMARY KEY) ENGINE=InnoDB;\n`;
  stock+=insert('rc_stock',['sku'],variants.filter(v=>v.sourceAvailable).map(v=>[v.sku]));
  stock+=`CREATE TEMPORARY TABLE rc_init AS SELECT v.id FROM product_variants v JOIN rc_stock s ON s.sku=v.sku JOIN products p ON p.id=v.product_id WHERE p.code LIKE 'BT-%' AND v.stock_initialized=0 AND v.stock_quantity=0 AND NOT EXISTS(SELECT 1 FROM inventory_movements m WHERE m.variant_id=v.id);\n`;
  stock+=`INSERT INTO inventory_movements(variant_id,delta_quantity,reason,operation_key,actor_id) SELECT id,5,'INITIAL',CONCAT('real-catalog-200-demo-',id),NULL FROM rc_init;\nUPDATE product_variants v JOIN rc_init i ON i.id=v.id SET v.stock_quantity=5,v.stock_initialized=1,v.version=v.version+1;\nDROP TEMPORARY TABLE rc_init,rc_stock;\nCOMMIT;\n`;
  await fs.writeFile(path.join(out,'02_demo_stock.sql'),stock);
  const hide=`-- OPTIONAL: hides old placeholder-photo catalog entries. Does not delete orders, variants or products.\nSET NAMES utf8mb4;\nSTART TRANSACTION;\nUPDATE products p SET p.lifecycle_status='INACTIVE',p.catalog_revision=p.catalog_revision+1,p.version=p.version+1 WHERE (p.code REGEXP '^SVL-00[1-9]$|^SVL-01[0-2]$|^SV-1[01][0-9]$|^SV-120$') AND p.lifecycle_status='ACTIVE' AND EXISTS(SELECT 1 FROM product_images i WHERE i.product_id=p.id AND i.media_kind='LOCAL_SPRITE') AND NOT EXISTS(SELECT 1 FROM product_images i WHERE i.product_id=p.id AND i.media_kind='FILE');\nINSERT INTO assistant_catalog_sync_jobs(product_id,revision,pending,force_refresh,next_attempt_at) SELECT p.id,p.catalog_revision,1,1,CURRENT_TIMESTAMP(6) FROM products p WHERE p.lifecycle_status='INACTIVE' AND (p.code REGEXP '^SVL-00[1-9]$|^SVL-01[0-2]$|^SV-1[01][0-9]$|^SV-120$') ON DUPLICATE KEY UPDATE revision=VALUES(revision),pending=1,force_refresh=1,next_attempt_at=CURRENT_TIMESTAMP(6);\nCOMMIT;\n`;
  await fs.writeFile(path.join(out,'03_hide_old_placeholder_products.sql'),hide);
  await fs.writeFile(path.join(out,'04_verify.sql'),`SELECT COUNT(*) AS new_products FROM products WHERE code IN (${products.map(p=>sql(p.code)).join(',')});\nSELECT COUNT(*) AS new_variants,SUM(v.stock_quantity) AS local_stock FROM product_variants v JOIN products p ON p.id=v.product_id WHERE p.code IN (${products.map(p=>sql(p.code)).join(',')});\nSELECT p.code,p.name,c.name AS color,i.storage_key FROM product_images i JOIN products p ON p.id=i.product_id LEFT JOIN colors c ON c.id=i.color_id WHERE p.code LIKE 'BT-%' ORDER BY p.id,i.position;\n`);
}

async function materialize() {
  const manifest=JSON.parse(await fs.readFile(path.join(out,'catalog.json'),'utf8'));
  await fs.mkdir(path.join(out,'media'),{recursive:true});
  const images=manifest.products.flatMap(p=>p.colorways.map(c=>c.image));
  await mapLimit(images,5,async info=>{
    if(!/^[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}\.(jpg|png)$/.test(info.key) || new URL(info.downloadUrl).hostname!=='cdn.hstatic.net') throw new Error('Invalid catalog image entry');
    const file=path.join(out,'media',info.key);
    let bytes;
    try {bytes=await fs.readFile(file);} catch {bytes=Buffer.from(await(await get(info.downloadUrl)).arrayBuffer());}
    if(hash(bytes)!==info.sha256) throw new Error(`Source image changed; cannot reproduce ${info.key}`);
    await fs.writeFile(file,bytes);
  });
  console.log(JSON.stringify({downloadedOrVerifiedImages:images.length,output:path.join(out,'media')}));
}

if (process.argv.includes('--fetch')) await fetchCatalog();
else if (process.argv.includes('--build')) await build();
else if (process.argv.includes('--materialize')) await materialize();
else {
  const all = (await loadProducts()).map(candidate).filter(Boolean);
  console.log(JSON.stringify({ candidates: all.length, models: new Set(all.map(p => `${p.model}:${p.gender}`)).size,
    colors: [...new Set(all.map(p => p.color))], types: [...new Set(all.map(p => p.source.product_type))],
    sample: all.slice(0, 3).map(p => ({ model: p.model, color: p.color, price: p.price, source: `https://bitis.com.vn/products/${p.source.handle}`, image: p.image.src })) }, null, 2));
}
