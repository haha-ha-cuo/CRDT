import { ServiceError } from '../../common/errors.js'

export class UserPermission {
  constructor({ userId, role }) {
    if (!userId || !['view', 'edit', 'owner'].includes(role)) {
      throw new ServiceError(403, 'No document access')
    }
    this.userId = userId
    this.role = role
  }

  get writable() {
    return this.role === 'owner' || this.role === 'edit'
  }
}
