import { getPersistence } from '@y/websocket-server/utils'

export async function closeStorage() {
  await getPersistence()?.provider.destroy()
}
