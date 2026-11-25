import { createHash } from 'node:crypto';
import { constants, copyFileSync, existsSync, lstatSync, mkdirSync, readFileSync, realpathSync, writeFileSync } from 'node:fs';
import { dirname, join, resolve, sep } from 'node:path';
import { fileURLToPath } from 'node:url';

// Create readable browsing copies. UUID files remain the website's storage keys.
const projectRoot = resolve(dirname(fileURLToPath(import.meta.url)), '../..');
const sourceRoot = realpathSync(resolve(process.argv[2] ?? join(projectRoot, 'backend/uploads/catalog')));
const destinationRoot = join(sourceRoot, 'theo-danh-muc');
const manifest = JSON.parse(readFileSync(join(projectRoot, 'output/catalog-200/catalog.json'), 'utf8'));
const slug = value => value.normalize('NFD').replace(/[\u0300-\u036f]/g, '')
  .replace(/[đĐ]/g, 'd').toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, '');
const sha256 = path => createHash('sha256').update(readFileSync(path)).digest('hex');
const csv = value => `"${String(value).replaceAll('"', '""')}"`;

function ensureDirectory(path) {
  if (existsSync(path)) {
    const stat = lstatSync(path);
    if (stat.isSymbolicLink() || !stat.isDirectory()) throw new Error(`Unsafe directory: ${path}`);
  } else {
    mkdirSync(path);
  }
}

const names = new Set();
const images = manifest.products.flatMap(product => product.colorways.map(colorway => {
  const { key, sha256: expectedHash } = colorway.image;
  if (!/^[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}\.(jpg|png)$/.test(key)) {
    throw new Error(`Invalid original image key: ${key}`);
  }
  if (!/^[A-Z0-9-]+$/.test(product.model)) throw new Error('Invalid model code');
  const category = slug(product.category);
  const color = slug(colorway.color);
  if (!category || !color) throw new Error('Missing category or color');
  const relativePath = `${category}/${product.model}_${color}.${key.split('.').at(-1)}`;
  if (names.has(relativePath)) throw new Error(`Duplicate readable filename: ${relativePath}`);
  names.add(relativePath);
  const source = join(sourceRoot, key);
  if (lstatSync(source).isSymbolicLink() || sha256(source) !== expectedHash) {
    throw new Error(`Original image differs from catalog: ${key}`);
  }
  return { product, colorway, relativePath, source, expectedHash };
}));

ensureDirectory(destinationRoot);
let copied = 0;
for (const image of images) {
  const target = resolve(destinationRoot, image.relativePath);
  if (!target.startsWith(destinationRoot + sep)) throw new Error('Invalid destination');
  ensureDirectory(dirname(target));
  if (existsSync(target)) {
    if (lstatSync(target).isSymbolicLink() || sha256(target) !== image.expectedHash) {
      throw new Error(`Existing browsing copy differs: ${target}`);
    }
  } else {
    copyFileSync(image.source, target, constants.COPYFILE_EXCL);
    copied++;
  }
}

const indexPath = join(destinationRoot, 'danh-sach-anh.csv');
if (existsSync(indexPath) && lstatSync(indexPath).isSymbolicLink()) throw new Error('Unsafe CSV path');
const rows = [['Danh mục', 'Mã mẫu', 'Tên sản phẩm', 'Màu', 'Ảnh dễ đọc', 'Ảnh gốc dùng trên web'],
  ...images.map(({ product, colorway, relativePath }) => [
    product.category, product.model, product.name, colorway.color, relativePath, colorway.image.key,
  ])];
writeFileSync(indexPath, '\uFEFF' + rows.map(row => row.map(csv).join(',')).join('\r\n') + '\r\n', 'utf8');
console.log(JSON.stringify({ folder: destinationRoot, products: manifest.products.length,
  categories: new Set(manifest.products.map(product => product.category)).size,
  images: images.length, copied, index: indexPath }, null, 2));
