export class Connection {
  constructor(socket, credentials, permission) {
    this.socket = socket
    this.credentials = credentials
    this.permission = permission
    this.awarenessId = null
    this.alive = true
    this.queuedBytes = 0
  }
}
