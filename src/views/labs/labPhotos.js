const categoryPhotos = {
  计算机: 'computer.jpg',
  生物: 'biology.jpg',
  化学: 'chemistry.jpg',
  物理: 'physics.jpg',
  工程: 'engineering.jpg',
}

export function sampleLabPhoto(lab) {
  const file = lab.code === 'A-305' ? 'computer-a305.jpg' : categoryPhotos[lab.category]
  return new URL('lab-photos/' + file, document.baseURI).pathname
}
export function uploadedLabPhoto(id) {
  return new URL('api/labs/' + id + '/photo', document.baseURI).pathname
}
