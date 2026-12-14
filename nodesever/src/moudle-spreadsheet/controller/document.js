import { documentIdFromPath } from '../../common/document.js'
import { documentState } from '../service/persistence.js'

export async function getDocumentState(request, response) {
  response.setHeader('Cache-Control', 'no-store')
  if (!request.headers.authorization) {
    response.writeHead(401)
    return response.end()
  }
  try {
    const id = documentIdFromPath(request.url, '/documents/')
    const state = await documentState(id, {
      authorization: request.headers.authorization,
      documentToken: request.headers['x-document-token'],
    })
    response.writeHead(200, { 'Content-Type': 'application/json' })
    response.end(JSON.stringify(state))
  } catch (error) {
    response.writeHead(error.status ?? 503)
    response.end()
  }
}
