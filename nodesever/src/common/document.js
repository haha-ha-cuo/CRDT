import { ServiceError } from './errors.js'

export function documentIdFromPath(path, prefix = '/') {
  const id = path.split('?')[0].slice(prefix.length)
  if (!path.startsWith(prefix) || !/^[a-zA-Z0-9_-]{1,128}$/.test(id)) {
    throw new ServiceError(400, 'Invalid document ID')
  }
  return id
}
