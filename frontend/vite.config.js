const backendUrl = process.env.TRANSCRIPTION_BACKEND_URL || 'http://localhost:8080'

export default {
  server: {
    proxy: {
      '/api/live-transcription': { target: backendUrl, ws: true },
      '/api': backendUrl,
    },
  },
}
