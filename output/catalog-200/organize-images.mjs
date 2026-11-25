import { createHash, randomUUID } from 'node:crypto';
import { constants, copyFileSync, existsSync, lstatSync, mkdirSync, readFileSync,
  realpathSync, renameSync, unlinkSync, writeFileSync } from 'node:fs';
import { dirname, join, resolve, sep } from 'node:path';
import { fileURLToPath } from 'node:url';

// Public UUID keys stay stable; the index points them at the sole categorized file.
const packRoot = dirname(fileURLToPath(import.meta.url));
const requestedRoot = resolve(process.argv[2] ?? join(packRoot, '../../backend/uploads/catalog'));
mkdirSync(requestedRoot, { recursive: true });
const storageRoot = realpathSync(requestedRoot);
const sourceRoot = realpathSync(resolve(process.argv[3] ?? storageRoot));
const destinationRoot = join(storageRoot, 'theo-danh-muc');
const manifest = JSON.parse(readFileSync(join(packRoot, 'catalog.json'), 'utf8'));
const slug = value => value.normalize('NFD').replace(/[\u0300-\u036f]/g, '')
  .replace(/[đĐ]/g, 'd').replace(/['’]/g, '').toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, '');
const sha256 = path => createHash('sha256').update(readFileSync(path)).digest('hex');
const csv = value => `"${String(value).replaceAll('"', '""')}"`;

function ensureDirectory(path) {
  if (existsSync(path)) {
    const stat = lstatSync(path);
    if (stat.isSymbolicLink() || !stat.isDirectory()) throw new Error(`Unsafe directory: ${path}`);
  } else mkdirSync(path);
}

function verify(path, hash) {
  const stat = lstatSync(path);
  if (!stat.isFile() || stat.isSymbolicLink() || sha256(path) !== hash) {
    throw new Error(`Image differs from catalog: ${path}`);
  }
}

function atomicWrite(path, text) {
  if (existsSync(path) && lstatSync(path).isSymbolicLink()) throw new Error(`Unsafe index: ${path}`);
  const temporary = `${path}.${randomUUID()}.tmp`;
  writeFileSync(temporary, text, { encoding: 'utf8', flag: 'wx' });
  renameSync(temporary, path);
}

ensureDirectory(destinationRoot);
// Resolve identical catalog names deterministically, without putting model codes in filenames.
const productNames = new Map();
const usedProductNames = new Set();
for (const product of [...manifest.products].sort((a, b) => a.model.localeCompare(b.model, 'en'))) {
  if (!/^[A-Z0-9]+$/.test(product.model)) throw new Error('Invalid model code');
  const base = slug(product.name.replace(new RegExp(`\\b${product.model}\\b`, 'gi'), ''));
  if (!base) throw new Error('Missing product name');
  const category = slug(product.category);
  let name = base;
  let suffix = 1;
  while (usedProductNames.has(`${category}/${name}`)) name = `${base}-${++suffix}`;
  usedProductNames.add(`${category}/${name}`);
  productNames.set(product.model, name);
}
const names = new Set();
const images = manifest.products.flatMap(product => product.colorways.map(colorway => {
  const { key, sha256: expectedHash } = colorway.image;
  if (!/^[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}\.(jpg|png)$/.test(key)) throw new Error('Invalid image key');
  if (!/^[A-Z0-9]+$/.test(product.model)) throw new Error('Invalid model code');
  const category = slug(product.category);
  const color = slug(colorway.color);
  if (!category || !color) throw new Error('Missing category or color');
  const ext = key.split('.').at(-1);
  const relativePath = `${category}/${productNames.get(product.model)}_${color}.${ext}`;
  if (names.has(relativePath)) throw new Error(`Duplicate filename: ${relativePath}`);
  names.add(relativePath);
  const source = join(sourceRoot, key);
  const oldName = join(destinationRoot, category, `${product.model}_${color}.${ext}`);
  const target = resolve(destinationRoot, relativePath);
  if (!target.startsWith(destinationRoot + sep)) throw new Error('Invalid destination');
  ensureDirectory(dirname(target));
  if (!existsSync(source) && !existsSync(oldName) && !existsSync(target)) throw new Error(`Missing image: ${key}`);
  if (existsSync(source)) verify(source, expectedHash);
  if (existsSync(oldName)) verify(oldName, expectedHash);
  if (existsSync(target)) verify(target, expectedHash);
  return { product, colorway, relativePath, source: existsSync(source) ? source : oldName, oldName, target, expectedHash };
}));

let copied = 0;
for (const image of images) {
  if (!existsSync(image.target)) {
    copyFileSync(image.source, image.target, constants.COPYFILE_EXCL);
    verify(image.target, image.expectedHash);
    copied++;
  }
}

// Publish all mappings before deleting any old file. No database changes needed.
atomicWrite(join(storageRoot, '.catalog-200-images.properties'),
  '# UUID public key = sole image file relative to catalog storage root\n' +
  images.map(image => `${image.colorway.image.key}=theo-danh-muc/${image.relativePath}`).join('\n') + '\n');
const rows = [['Danh mục', 'Mã mẫu', 'Tên sản phẩm', 'Màu', 'File ảnh đang dùng', 'Mã ảnh trong database'],
  ...images.map(({ product, colorway, relativePath }) => [
    product.category, product.model, product.name, colorway.color, relativePath, colorway.image.key,
  ])];
atomicWrite(join(destinationRoot, 'danh-sach-anh.csv'),
  '\uFEFF' + rows.map(row => row.map(csv).join(',')).join('\r\n') + '\r\n');

let removed = 0;
let removedModelNames = 0;
for (const image of images) {
  const original = join(storageRoot, image.colorway.image.key);
  if (dirname(original) !== storageRoot) throw new Error('Invalid original file path');
  if (existsSync(original)) {
    verify(original, image.expectedHash);
    verify(image.target, image.expectedHash);
    unlinkSync(original);
    removed++;
  }
  if (existsSync(image.oldName)) {
    if (!image.oldName.startsWith(destinationRoot + sep) || image.oldName === image.target) throw new Error('Invalid old filename');
    verify(image.oldName, image.expectedHash);
    verify(image.target, image.expectedHash);
    unlinkSync(image.oldName);
    removedModelNames++;
  }
}
console.log(JSON.stringify({ folder: destinationRoot, products: manifest.products.length,
  categories: new Set(manifest.products.map(product => product.category)).size,
  images: images.length, copied, removedOriginals: removed, removedModelNames }, null, 2));
