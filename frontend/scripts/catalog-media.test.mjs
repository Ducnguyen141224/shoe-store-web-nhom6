import test from 'node:test';
import assert from 'node:assert/strict';
import { imagesForColor, initialColorName } from '../src/lib/product-images.ts';

const photo=(id,colorId,primaryImage=false)=>({id,colorId,primaryImage,position:id,url:`/api/v1/media/${id}.jpg`});
test('choosing black never shows the white primary image',()=>{
  const white=photo(1,1,true),black=photo(2,2);
  assert.deepEqual(imagesForColor([white,black],2),[black]);
  assert.deepEqual(imagesForColor([white],2),[]);
});
test('a color-specific image takes priority over a shared primary image',()=>{
  const generic=photo(1,null,true),black=photo(2,2);
  assert.deepEqual(imagesForColor([generic,black],2),[black,generic]);
});
test('the initial swatch follows the API selected color instead of the first listed color',()=>{
  const product={selectedColorId:2,colors:[{name:'Trắng'},{name:'Đen'}],variants:[{color:{id:1,name:'Trắng'}},{color:{id:2,name:'Đen'}}]};
  assert.equal(initialColorName(product),'Đen');
  assert.equal(initialColorName({...product,selectedColorId:null}),'Trắng');
});
test('no selection or gallery cannot silently display a photo of a different color',()=>{
  assert.deepEqual(imagesForColor([photo(1,1)],null),[]);
  assert.deepEqual(imagesForColor(undefined,2),[]);
});
