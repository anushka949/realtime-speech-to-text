const transcriptsPath = '/api/transcripts'

async function request(path, method, text) {
  const options = { method }
  if (text !== undefined) {
    options.headers = { 'Content-Type': 'application/json' }
    options.body = JSON.stringify({ text })
  }

  const response = await fetch(path, options)
  if (!response.ok) {
    throw new Error(`The API returned HTTP ${response.status}.`)
  }

  if (response.status !== 204) {
    return response.json()
  }
}

export const getTranscripts = () => request(transcriptsPath, 'GET')
export const createTranscript = (text) => request(transcriptsPath, 'POST', text)
export const updateTranscript = (id, text) =>
  request(`${transcriptsPath}/${id}`, 'PUT', text)
export const deleteTranscript = (id) => request(`${transcriptsPath}/${id}`, 'DELETE')
