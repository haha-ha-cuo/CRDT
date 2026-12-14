export const host = process.env.HOST || 'localhost'
export const port = Number(process.env.PORT || 1234)

if (!Number.isInteger(port) || port < 1 || port > 65535) {
  throw new Error('PORT must be an integer between 1 and 65535')
}
