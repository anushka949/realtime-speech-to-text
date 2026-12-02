import { useEffect, useRef, useState } from 'react'
import workletUrl from './pcm-worklet.js?url'

const SUPPORTED_RECORDING_TYPES = [
  'audio/webm;codecs=opus',
  'audio/webm',
  'audio/ogg;codecs=opus',
  'audio/mp4',
]

function pickRecordingMimeType() {
  if (typeof MediaRecorder === 'undefined' || typeof MediaRecorder.isTypeSupported !== 'function') {
    return ''
  }
  return SUPPORTED_RECORDING_TYPES.find((type) => MediaRecorder.isTypeSupported(type)) || ''
}

function stopStreamTracks(stream) {
  stream?.getTracks().forEach((track) => track.stop())
}

function stopRecorder(session) {
  const recorder = session.recorder
  if (recorder && recorder.state !== 'inactive') {
    recorder.stop()
    return true
  }
  return false
}

function releaseAudio(session) {
  session.source?.disconnect()
  session.capture?.disconnect()
  if (!stopRecorder(session)) {
    stopStreamTracks(session.stream)
  }
  if (session.audio?.state !== 'closed') session.audio?.close().catch(() => {})
}

export function useLiveTranscription(onTranscript) {
  const active = useRef(null)
  const [status, setStatus] = useState('idle')
  const [error, setError] = useState('')
  const [audioBlobs, setAudioBlobs] = useState([])

  useEffect(() => () => {
    const session = active.current
    if (!session) return
    session.cancelled = true
    active.current = null
    clearTimeout(session.timer)
    releaseAudio(session)
    session.socket?.close()
  }, [])

  async function finish(session, message = '') {
    if (active.current !== session || session.closing) return
    session.closing = true
    clearTimeout(session.timer)
    releaseAudio(session)
    session.socket?.close()
    if (session.recordingFinished) {
      setStatus('finishing')
      await session.recordingFinished
    }
    if (active.current !== session) return
    active.current = null
    setStatus('idle')
    setError(message || session.recordingError || '')
  }

  function clearAudio() {
    setAudioBlobs([])
  }

  async function start() {
    if (active.current) return
    const session = { cancelled: false, chunks: [] }
    active.current = session
    setError('')
    setStatus('connecting')

    try {
      if (!navigator.mediaDevices?.getUserMedia) {
        throw new Error('Microphone access requires localhost or HTTPS.')
      }
      session.audio = new AudioContext({ sampleRate: 16000 })
      const resume = session.audio.resume()
      resume.catch(() => {})
      session.stream = await navigator.mediaDevices.getUserMedia({ audio: { channelCount: 1 } })
      if (active.current !== session) {
        stopStreamTracks(session.stream)
        return
      }
      await resume
      await session.audio.audioWorklet.addModule(workletUrl)
      if (active.current !== session) return

      const url = new URL('/api/live-transcription', window.location.href)
      url.protocol = url.protocol === 'https:' ? 'wss:' : 'ws:'
      const socket = new WebSocket(url)
      session.socket = socket
      session.timer = setTimeout(() => finish(session, 'Gemini Live took too long to connect.'), 20000)

      socket.onmessage = ({ data }) => {
        if (active.current !== session || session.closing) return
        try {
          const event = JSON.parse(data)
          if (event.type === 'ready') {
            clearTimeout(session.timer)
            try {
              if (typeof MediaRecorder === 'undefined') {
                throw new Error('This browser does not support audio recording.')
              }
              const mimeType = pickRecordingMimeType()
              const recorder = mimeType
                ? new MediaRecorder(session.stream, { mimeType })
                : new MediaRecorder(session.stream)
              recorder.ondataavailable = (eventChunk) => {
                if (eventChunk.data && eventChunk.data.size > 0) {
                  session.chunks.push(eventChunk.data)
                }
              }
              const recordingFinished = new Promise((resolve) => {
                recorder.onstop = () => {
                  if (!session.cancelled && session.chunks.length > 0) {
                    const type = recorder.mimeType || mimeType || 'audio/webm'
                    const blob = new Blob(session.chunks, { type })
                    setAudioBlobs((recordings) => [...recordings, blob])
                  }
                  resolve()
                }
                recorder.onerror = () => {
                  session.recordingError = 'Could not capture the audio recording.'
                  if (!session.cancelled) setError(session.recordingError)
                  resolve()
                }
              })
              recorder.start()
              session.recorder = recorder
              session.recordingFinished = recordingFinished
            } catch (problem) {
              session.recordingError = problem.message || 'Could not start the audio recorder.'
              setError(session.recordingError)
            }
            session.source = session.audio.createMediaStreamSource(session.stream)
            session.capture = new AudioWorkletNode(session.audio, 'pcm-capture')
            session.capture.port.onmessage = ({ data: chunk }) => {
              if (socket.readyState !== WebSocket.OPEN) return
              if (chunk === 'stopped') {
                socket.send('stop')
              } else if (socket.bufferedAmount > 32000) {
                finish(session, 'The connection is too slow for live audio.')
              } else {
                socket.send(chunk)
              }
            }
            session.source.connect(session.capture)
            session.capture.connect(session.audio.destination)
            setStatus('listening')
          } else if (event.type === 'transcript') {
            onTranscript(event.text)
          } else if (event.type === 'done') {
            finish(session)
          } else if (event.type === 'error') {
            finish(session, event.message)
          }
        } catch {
          finish(session, 'Could not process the live transcription.')
        }
      }
      socket.onclose = () => finish(session, 'The live transcription connection closed.')
      socket.onerror = () => finish(session, 'Could not reach the Spring Boot live transcription endpoint.')
    } catch (problem) {
      finish(session, problem.name === 'NotAllowedError' ? 'Allow microphone access in your browser.' : problem.message)
    }
  }

  function stop() {
    const session = active.current
    if (!session) return
    if (!session.capture) {
      finish(session)
      return
    }

    setStatus('finishing')
    session.source.disconnect()
    stopRecorder(session)
    stopStreamTracks(session.stream)
    session.capture.port.postMessage('flush')
    session.timer = setTimeout(() => finish(session, 'Stopped waiting for more text. Review the transcript before saving.'), 8000)
  }

  return { status, error, audioBlobs, clearAudio, start, stop }
}
