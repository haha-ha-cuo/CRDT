export class Room {
  constructor(documentId) {
    this.documentId = documentId
    this.state = null
    this.awareness = null
    this.connections = new Set()
    this.tail = Promise.resolve()
    this.pending = 0
    this.invalid = false
    this.checking = false
  }
}
