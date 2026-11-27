export default {
  server: {
    proxy: {
      '/api/live-transcription': { target: 'http://localhost:8080', ws: true },
      '/api': 'http://localhost:8080',
    },
  },
}
