const fs=require('fs');
fs.mkdirSync('www',{recursive:true});
fs.copyFileSync('node_modules/jszip/dist/jszip.min.js','www/jszip.min.js');
console.log('jszip скопирован в www/');
