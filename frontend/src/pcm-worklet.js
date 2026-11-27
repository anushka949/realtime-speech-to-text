class PcmCapture extends AudioWorkletProcessor {
  constructor() {
    super()
    this.buffer = new ArrayBuffer(3200)
    this.samples = new DataView(this.buffer)
    this.offset = 0
    this.port.onmessage = () => {
      if (this.offset) this.port.postMessage(this.buffer.slice(0, this.offset))
      this.port.postMessage('stopped')
    }
  }

  process(inputs) {
    const channel = inputs[0]?.[0]
    if (!channel) return true

    for (const sample of channel) {
      const clipped = Math.max(-1, Math.min(1, sample))
      this.samples.setInt16(this.offset, clipped * (clipped < 0 ? 32768 : 32767), true)
      this.offset += 2
      if (this.offset === this.buffer.byteLength) {
        this.port.postMessage(this.buffer, [this.buffer])
        this.buffer = new ArrayBuffer(3200)
        this.samples = new DataView(this.buffer)
        this.offset = 0
      }
    }
    return true
  }
}

registerProcessor('pcm-capture', PcmCapture)
