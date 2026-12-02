const transcriptsPath = '/api/transcripts'

const EXTENSION_BY_MIME = {
  'audio/ogg': 'ogg',
  'audio/wav': 'wav',
  'audio/x-wav': 'wav',
  'audio/mp4': 'mp4',
  'audio/mpeg': 'mp3',
}

async function request(path, method, payload) {
  const options = { method }
  if (payload instanceof FormData) {
    options.body = payload
  } else if (payload !== undefined) {
    options.headers = { 'Content-Type': 'application/json' }
    options.body = JSON.stringify({ text: payload })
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

function transcriptPayload(text, audioBlobs) {
  if (!audioBlobs.length) return text
  const formData = new FormData()
  formData.append('text', text)
  for (const audioBlob of audioBlobs) {
    const baseMime = (audioBlob.type || 'audio/webm').split(';')[0].trim().toLowerCase()
    const extension = EXTENSION_BY_MIME[baseMime] || 'webm'
    formData.append('audio', audioBlob, `recording.${extension}`)
  }
  return formData
}

export const createTranscript = (text, audioBlobs = []) =>
  request(transcriptsPath, 'POST', transcriptPayload(text, audioBlobs))

export const updateTranscript = (id, text, audioBlobs = []) =>
  request(`${transcriptsPath}/${id}`, 'PUT', transcriptPayload(text, audioBlobs))
export const deleteTranscript = (id) => request(`${transcriptsPath}/${id}`, 'DELETE')
