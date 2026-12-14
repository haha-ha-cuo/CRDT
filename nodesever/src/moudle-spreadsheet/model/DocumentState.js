import * as Y from 'yjs'

export class DocumentState {
  constructor(documentId, snapshot) {
    this.documentId = documentId
    this.doc = new Y.Doc()
    this.preview = null
    this.generation = snapshot.generation
    this.snapshotSeq = snapshot.throughSeq
    this.seq = snapshot.throughSeq
  }

  destroy() {
    this.preview?.destroy()
    this.doc.destroy()
  }
}
