import React, { useEffect, useState } from 'react'
import { createRoot } from 'react-dom/client'
import { createTranscript, deleteTranscript, getTranscripts, updateTranscript } from './api.js'
import { useLiveTranscription } from './useLiveTranscription.js'
import './styles.css'

function App() {
  const [transcripts, setTranscripts] = useState([])
  const [draft, setDraft] = useState('')
  const [editingId, setEditingId] = useState(null)
  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)
  const [loadError, setLoadError] = useState('')
  const [message, setMessage] = useState('')
  const [actionError, setActionError] = useState('')
  const live = useLiveTranscription((text) => setDraft((current) => current + text))
  const recording = live.status !== 'idle'
  const busy = loading || saving || recording
  const[darkMode, setDarkMode] = useState(false); 
  const microphoneStatus = {
    idle: 'Microphone off',
    connecting: 'Connecting to Gemini Live…',
    listening: 'Listening…',
    finishing: 'Finishing transcription…',
  }[live.status]

  async function loadHistory() {
    setLoading(true)
    setLoadError('')
    try {
      setTranscripts(await getTranscripts())
    } catch (error) {
      setLoadError(`Could not load history. Check that Spring Boot is running on port 8080. ${error.message}`)
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    loadHistory()
  }, [])

  function resetEditor() {
    setEditingId(null)
    setDraft('')
  }

  async function save(event) {
    event.preventDefault()
    if (busy || !draft.trim()) return

    setSaving(true)
    setActionError('')
    setMessage('')
    try {
      if (editingId === null) {
        const created = await createTranscript(draft.trim())
        setTranscripts((history) => [created, ...history])
      } else {
        const updated = await updateTranscript(editingId, draft.trim())
        setTranscripts((history) => history.map((item) => item.id === updated.id ? updated : item))
      }
      resetEditor()
      setMessage('Transcript saved.')
    } catch (error) {
      setActionError(`Could not save the transcript. ${error.message}`)
    } finally {
      setSaving(false)
    }
  }

  async function remove(id) {
    if (!window.confirm('Delete this transcript?')) return

    setSaving(true)
    setActionError('')
    setMessage('')
    try {
      await deleteTranscript(id)
      setTranscripts((history) => history.filter((item) => item.id !== id))
      if (editingId === id) resetEditor()
      setMessage('Transcript deleted.')
    } catch (error) {
      setActionError(`Could not delete the transcript. ${error.message}`)
    } finally {
      setSaving(false)
    }
  }

  function edit(transcript) {
    setEditingId(transcript.id)
    setDraft(transcript.text)
    setMessage('')
    setActionError('')
    document.getElementById('transcript-text').focus()
  }

  return (
    <main>
      <header className="page-header">
        <h1>Transcript dashboard</h1>
        <p>Speak in Hindi, English, or a mix of both. Review the text before saving it.</p>
      </header>
      <div className="workspace">
        <form className="panel" onSubmit={save}>
          <h2>{editingId === null ? 'New transcript' : 'Edit transcript'}</h2>
          <div className="microphone" data-listening={live.status === 'listening'}>
            <div className="microphone-status">
              <span className="status-dot" aria-hidden="true" />
              <span role="status">{microphoneStatus}</span>
            </div>
            <button type="button" className="microphone-button" disabled={saving || live.status === 'finishing'}
              onClick={recording ? live.stop : () => {
                if (draft && !/\s$/.test(draft)) setDraft(draft + ' ')
                live.start()
              }}>
              {recording ? 'Stop microphone' : 'Start microphone'}
            </button>
          </div>
          {live.error && <p role="alert">{live.error}</p>}
          <label htmlFor="transcript-text">Transcript text</label>
          <textarea
            id="transcript-text"
            value={draft}
            onChange={(event) => setDraft(event.target.value)}
            placeholder="Type or paste transcript text"
            disabled={saving || recording}
            dir="auto"
            rows={9}
            required
          />
          <div className="actions editor-actions">
            <button type="submit" disabled={busy || Boolean(loadError) || !draft.trim()}>
              {editingId === null ? 'Save transcript' : 'Save changes'}
            </button>
            <button onClick={()=> setDarkMode(!darkMode)} >{darkMode? "light Mode" : "DarkMode"}</button>
            {editingId !== null && (
              <button type="button" className="secondary" disabled={saving || recording} onClick={resetEditor}>
                Cancel edit
              </button>
            )}
          </div>
        </form>
        <section className="panel" aria-labelledby="history-heading">
          <div className="history-heading">
            <h2 id="history-heading">Saved transcripts</h2>
            {!loading && !loadError && <span className="history-count">{transcripts.length} saved</span>}
          </div>
          <div role="status">{loading ? 'Loading transcripts…' : message}</div>
          {actionError && <p role="alert">{actionError}</p>}
          {loadError && (
            <>
              <p role="alert">{loadError}</p>
              <button type="button" className="secondary" onClick={loadHistory}>Retry</button>
            </>
          )}
          {!loading && !loadError && transcripts.length === 0 && <p className="empty">No transcripts saved yet.</p>}
          <ul>
            {transcripts.map((transcript) => (
              <li key={transcript.id}>
                <time dateTime={transcript.createdAt}>
                  {new Date(transcript.createdAt).toLocaleString()}
                </time>
                <p className="transcript" dir="auto">{transcript.text}</p>
                <div className="actions">
                  <button type="button" className="secondary" disabled={busy} onClick={() => edit(transcript)}>
                    Edit
                  </button>
                  <button type="button" className="danger" disabled={busy} onClick={() => remove(transcript.id)}>
                    Delete
                  </button>
                  
                </div>
              </li>
            ))}
          </ul>
        </section>
      </div>
    </main>
  )
}

createRoot(document.getElementById('root')).render(<App />)
