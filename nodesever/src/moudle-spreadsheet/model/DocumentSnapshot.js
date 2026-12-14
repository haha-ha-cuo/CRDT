export class DocumentSnapshot {
  constructor(generation, throughSeq, encodingVersion, bytes) {
    this.generation = generation
    this.throughSeq = throughSeq
    this.encodingVersion = encodingVersion
    this.bytes = bytes
  }
}
