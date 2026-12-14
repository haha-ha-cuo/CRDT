export class DocumentUpdate {
  constructor(updateId, userId, generation, bytes) {
    this.updateId = updateId
    this.userId = userId
    this.generation = generation
    this.bytes = bytes
  }
}
