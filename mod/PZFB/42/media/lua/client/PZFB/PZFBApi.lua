-- PZFB — Video Framebuffer: Public API
-- Usage: require "PZFB/PZFBApi"
--
-- Example:
--   local fb = PZFB.create(256, 240)
--   -- In render():
--   if PZFB.isReady(fb) then
--       self:drawTextureScaled(PZFB.getTexture(fb), x, y, w, h, 1, 1, 1, 1)
--   end

require "PZFB/PZFBInit"

PZFB = PZFB or {}

--- Check if PZFB is available (class files deployed).
--- @return boolean
function PZFB.isAvailable()
    return PZFB.AVAILABLE == true
end

--- Get the PZFB version string.
--- @return string|nil version string, or nil if unavailable
function PZFB.getVersion()
    return PZFB.VERSION
end

-- === Sessions (1.8.0 class files, API level 2) ===
--
-- The game/stream ring buffer is ONE shared slot. Every gameStart/gameStartArgs/streamStart
-- claims it with a new session id (one counter shared by games and streams). Store the id
-- your mod received and use the scoped stop / frame calls so closing your window can never
-- kill another mod's game or video. With 1.7.x class files the id is nil and everything
-- falls back to the legacy unconditional behavior.

local _sessionsSupported = nil -- cached once the check has actually run

--- Do the deployed class files support session ids (fbApiLevel() >= 2)?
--- Feature detection: a missing static method on an exposed class is a Kahlua error, hence pcall.
--- @return boolean
function PZFB.hasSessions()
    if not PZFB.AVAILABLE then return false end
    if _sessionsSupported == nil then
        local ok, level = pcall(function() return Color.fbApiLevel() end)
        if ok and type(level) == "number" and level >= 2 then
            _sessionsSupported = true
        else
            _sessionsSupported = false
        end
    end
    return _sessionsSupported
end

--- Id of the session currently occupying the shared slot (0 = none).
--- @return number|nil current id, or nil when sessions are unsupported
function PZFB.sessionId()
    if not PZFB.hasSessions() then return nil end
    return Color.fbSessionId()
end

--- Does `id` still own the shared slot?
--- Returns true when sessions are unsupported or id == nil (legacy behavior),
--- so callers can always write `if PZFB.ownsSession(myId) then ... end`.
--- @param id number|nil session id returned by gameStart/gameStartArgs/streamStart
--- @return boolean
function PZFB.ownsSession(id)
    if id == nil then return true end
    if not PZFB.hasSessions() then return true end
    return Color.fbSessionId() == id
end

--- Create a framebuffer with NEAREST filtering (pixel-perfect for emulators/pixel art).
--- GL texture allocation is async — poll isReady() before drawing or filling.
--- @param width number pixel width
--- @param height number pixel height
--- @return table|nil framebuffer handle, or nil if unavailable
function PZFB.create(width, height)
    if not PZFB.AVAILABLE then
        print("[PZFB] create() called but class files not deployed.")
        return nil
    end
    local tex = Color.fbCreate(width, height)
    if not tex then return nil end
    return { texture = tex, width = width, height = height }
end

--- Create a framebuffer with LINEAR filtering (smoother, better for video playback).
--- @param width number pixel width
--- @param height number pixel height
--- @return table|nil framebuffer handle, or nil if unavailable
function PZFB.createLinear(width, height)
    if not PZFB.AVAILABLE then
        print("[PZFB] createLinear() called but class files not deployed.")
        return nil
    end
    local tex = Color.fbCreateLinear(width, height)
    if not tex then return nil end
    return { texture = tex, width = width, height = height }
end

--- Check if a framebuffer's GL texture is ready for use.
--- @param fb table framebuffer handle from PZFB.create()
--- @return boolean
function PZFB.isReady(fb)
    if not fb or not fb.texture then return false end
    if not PZFB.AVAILABLE then return false end
    return Color.fbIsReady(fb.texture)
end

--- Fill a framebuffer with a solid RGBA color.
--- @param fb table framebuffer handle
--- @param r number red (0-255)
--- @param g number green (0-255)
--- @param b number blue (0-255)
--- @param a number alpha (0-255)
function PZFB.fill(fb, r, g, b, a)
    if not fb or not fb.texture then return end
    if not PZFB.AVAILABLE then return end
    Color.fbFill(fb.texture, r, g, b, a)
end

--- Load raw RGBA pixel data from a file into the framebuffer.
--- File must be exactly width * height * 4 bytes, raw RGBA, no header.
--- @param fb table framebuffer handle
--- @param path string absolute file path to raw RGBA data
--- @return boolean true if loaded successfully
function PZFB.loadRaw(fb, path)
    if not fb or not fb.texture then return false end
    if not PZFB.AVAILABLE then return false end
    return Color.fbLoadRaw(fb.texture, path)
end

--- Load a single frame from a concatenated raw RGBA file.
--- The file contains multiple frames of w*h*4 bytes each, back to back.
--- @param fb table framebuffer handle
--- @param path string absolute file path to concatenated raw RGBA data
--- @param frameIndex number zero-based frame index
--- @return boolean true if loaded successfully, false if out of range or error
function PZFB.loadRawFrame(fb, path, frameIndex)
    if not fb or not fb.texture then return false end
    if not PZFB.AVAILABLE then return false end
    return Color.fbLoadRawFrame(fb.texture, path, frameIndex)
end

--- Get the size of a file in bytes.
--- Useful for calculating total frame count: fileSize / (width * height * 4)
--- @param path string absolute file path
--- @return number file size in bytes, or -1 if file doesn't exist
function PZFB.fileSize(path)
    if not PZFB.AVAILABLE then return -1 end
    return Color.fbFileSize(path)
end

--- Get the underlying PZ Texture object for drawing.
--- Use with drawTextureScaled() in a UI panel's render() method.
--- @param fb table framebuffer handle
--- @return Texture|nil
function PZFB.getTexture(fb)
    if not fb then return nil end
    return fb.texture
end

--- Destroy a framebuffer and free its GL resources.
--- @param fb table framebuffer handle
function PZFB.destroy(fb)
    if not fb or not fb.texture then return end
    if PZFB.AVAILABLE then
        Color.fbDestroy(fb.texture)
    end
    fb.texture = nil
end

-- === Audio — Direct FMOD playback (bypasses sound bank system) ===

--- Load an audio file for playback. Stops any previously loaded audio.
--- @param path string absolute file path (OGG, WAV, MP3, etc.)
--- @return boolean true if loaded successfully
function PZFB.audioLoad(path)
    if not PZFB.AVAILABLE then return false end
    return Color.fbAudioLoad(path)
end

--- Start audio playback from the beginning.
--- @return boolean true if playback started
function PZFB.audioPlay()
    if not PZFB.AVAILABLE then return false end
    return Color.fbAudioPlay()
end

--- Pause audio playback (freezes position).
function PZFB.audioPause()
    if not PZFB.AVAILABLE then return end
    Color.fbAudioPause()
end

--- Resume audio playback from paused position.
function PZFB.audioResume()
    if not PZFB.AVAILABLE then return end
    Color.fbAudioResume()
end

--- Stop audio and release resources.
function PZFB.audioStop()
    if not PZFB.AVAILABLE then return end
    Color.fbAudioStop()
end

--- Set audio volume.
--- @param volume number 0.0 to 1.0
function PZFB.audioSetVolume(volume)
    if not PZFB.AVAILABLE then return end
    Color.fbAudioSetVolume(volume)
end

--- Seek audio to a position in milliseconds.
--- @param positionMs number position in milliseconds
function PZFB.audioSeek(positionMs)
    if not PZFB.AVAILABLE then return end
    Color.fbAudioSeek(positionMs)
end

--- Stop current audio, start fresh from a position in milliseconds.
--- More reliable than audioSeek for large jumps.
--- @param positionMs number position in milliseconds
--- @return boolean
function PZFB.audioPlayFrom(positionMs)
    if not PZFB.AVAILABLE then return false end
    return Color.fbAudioPlayFrom(positionMs)
end

--- Diagnostic: test audio seek behavior.
--- @param positionMs number position to seek to
--- @return string diagnostic info
function PZFB.audioSeekDiag(positionMs)
    if not PZFB.AVAILABLE then return "unavailable" end
    return Color.fbAudioSeekDiag(positionMs)
end

--- Get current audio playback position in milliseconds.
--- @return number position in milliseconds
function PZFB.audioGetPosition()
    if not PZFB.AVAILABLE then return 0 end
    return Color.fbAudioGetPosition()
end

--- Get total audio length in milliseconds.
--- @return number length in milliseconds
function PZFB.audioGetLength()
    if not PZFB.AVAILABLE then return 0 end
    return Color.fbAudioGetLength()
end

--- Check if audio is currently playing.
--- @return boolean
function PZFB.audioIsPlaying()
    if not PZFB.AVAILABLE then return false end
    return Color.fbAudioIsPlaying()
end

-- === Video Conversion (ffmpeg) ===

--- Start async video conversion. Non-blocking.
--- @param inputPath string absolute path to input video file
--- @param outputDir string absolute path to output directory
--- @param width number target width in pixels
--- @param height number target height in pixels
--- @return boolean true if conversion started
function PZFB.convertStart(inputPath, outputDir, width, height)
    if not PZFB.AVAILABLE then return false end
    return Color.fbConvertStart(inputPath, outputDir, width, height)
end

--- Poll conversion status.
--- @return number 0=idle, 1=running, 2=done, 3=error
function PZFB.convertStatus()
    if not PZFB.AVAILABLE then return 0 end
    return Color.fbConvertStatus()
end

--- Get conversion error message.
--- @return string error message, or empty string
function PZFB.convertError()
    if not PZFB.AVAILABLE then return "" end
    return Color.fbConvertError()
end

--- Reset conversion status to idle.
function PZFB.convertReset()
    if not PZFB.AVAILABLE then return end
    Color.fbConvertReset()
end

--- Check if ffmpeg is available on the system PATH.
--- @return boolean
function PZFB.ffmpegAvailable()
    if not PZFB.AVAILABLE then return false end
    return Color.fbFFmpegAvailable()
end

--- Get ffmpeg diagnostic info (for troubleshooting).
--- @return string diagnostic details
function PZFB.ffmpegDiag()
    if not PZFB.AVAILABLE then return "PZFB not available" end
    return Color.fbFFmpegDiag()
end

-- === Utilities ===

--- List files in a directory.
--- @param dirPath string absolute path to directory
--- @return string newline-separated filenames, or empty string
function PZFB.listDir(dirPath)
    if not PZFB.AVAILABLE then return "" end
    return Color.fbListDir(dirPath)
end

--- Read a text file and return its contents as a string.
--- @param path string absolute file path
--- @return string file contents, or empty string if file doesn't exist
function PZFB.readTextFile(path)
    if not PZFB.AVAILABLE then return "" end
    return Color.fbReadTextFile(path)
end

--- Copy a file. Creates parent directories if needed.
--- @param src string source absolute path
--- @param dst string destination absolute path
--- @return boolean true if copied successfully
function PZFB.copyFile(src, dst)
    if not PZFB.AVAILABLE then return false end
    return Color.fbCopyFile(src, dst)
end

-- === Streaming Video/Audio Playback ===

--- Start streaming video. Ends whatever game/stream session currently owns the shared slot.
--- @param inputPath string absolute path to video file
--- @param qualityScale number 0.0-1.0 fraction of source resolution (1.0 = full)
--- @param bufferFrames number frames in ring buffer (default 120)
--- @return number|nil session id (1.8.0 class files), nil with 1.7.x class files or when unavailable
function PZFB.streamStart(inputPath, qualityScale, bufferFrames)
    if not PZFB.AVAILABLE then return nil end
    local id = Color.fbStreamStart(inputPath, qualityScale or 1.0, bufferFrames or 120)
    if PZFB.hasSessions() then return id end
    return nil
end

--- Upload ring-buffer frame `frameIndex` into fb. Frames whose byte size is not
--- fb.width*fb.height*4 are refused (returns false).
--- @param fb table framebuffer handle
--- @param frameIndex number absolute frame index
--- @param id number|nil session id: when given (and supported) the upload only happens if id owns the slot
--- @return boolean true if an upload was queued
function PZFB.streamFrame(fb, frameIndex, id)
    if not fb or not fb.texture then return false end
    if not PZFB.AVAILABLE then return false end
    if id ~= nil and PZFB.hasSessions() then
        return Color.fbStreamFrameSession(fb.texture, frameIndex, id)
    end
    return Color.fbStreamFrame(fb.texture, frameIndex)
end

function PZFB.streamSeek(timeSec)
    if not PZFB.AVAILABLE then return end
    Color.fbStreamSeek(timeSec)
end

--- Stop streaming.
--- id == nil: legacy unconditional stop of the current stream session.
--- id given + sessions supported: stops only if id owns the slot (returns true/false).
--- id given + 1.7.x class files: legacy unconditional stop.
--- @param id number|nil session id from streamStart
--- @return boolean|nil
function PZFB.streamStop(id)
    if not PZFB.AVAILABLE then return end
    if id ~= nil and PZFB.hasSessions() then
        return Color.fbStreamStopSession(id)
    end
    Color.fbStreamStop()
end

function PZFB.streamStatus()
    if not PZFB.AVAILABLE then return 0 end
    return Color.fbStreamStatus()
end

function PZFB.streamError()
    if not PZFB.AVAILABLE then return "" end
    return Color.fbStreamError()
end

function PZFB.streamWidth()
    if not PZFB.AVAILABLE then return 0 end
    return Color.fbStreamWidth()
end

function PZFB.streamHeight()
    if not PZFB.AVAILABLE then return 0 end
    return Color.fbStreamHeight()
end

function PZFB.streamFps()
    if not PZFB.AVAILABLE then return 24 end
    return Color.fbStreamFps()
end

function PZFB.streamDuration()
    if not PZFB.AVAILABLE then return 0 end
    return Color.fbStreamDuration()
end

function PZFB.streamAudioPath()
    if not PZFB.AVAILABLE then return "" end
    return Color.fbStreamAudioPath()
end

function PZFB.streamAudioReady()
    if not PZFB.AVAILABLE then return false end
    return Color.fbStreamAudioReady()
end

function PZFB.streamAudioDone()
    if not PZFB.AVAILABLE then return false end
    return Color.fbStreamAudioDone()
end

function PZFB.streamTotalFrames()
    if not PZFB.AVAILABLE then return 0 end
    return Color.fbStreamTotalFrames()
end

function PZFB.streamBufferStart()
    if not PZFB.AVAILABLE then return 0 end
    return Color.fbStreamBufferStart()
end

function PZFB.streamBufferCount()
    if not PZFB.AVAILABLE then return 0 end
    return Color.fbStreamBufferCount()
end

-- === Game process (bidirectional I/O for interactive applications) ===

--- Launch a game process (legacy quoted-string args). Ends whatever session owns the shared slot.
--- @return number|nil session id (1.8.0 class files), nil with 1.7.x class files or when unavailable
function PZFB.gameStart(binaryPath, width, height, extraArgs)
    if not PZFB.AVAILABLE then return nil end
    local id = Color.fbGameStart(binaryPath, width, height, extraArgs or "")
    if PZFB.hasSessions() then return id end
    return nil
end

-- Preferred form (1.7.0+): pass arguments as a Lua table to bypass quote-parsing.
-- Each element is sent verbatim to the child process — spaces, quotes,
-- backslashes, and Unicode all pass through without escaping. Use this for any
-- path derived from user input (Windows usernames with spaces, OneDrive-redirected
-- Documents folders, ROM paths with apostrophes, etc.).
--- @return number|nil session id (1.8.0 class files), nil with 1.7.x class files or when unavailable
function PZFB.gameStartArgs(binaryPath, width, height, argv)
    if not PZFB.AVAILABLE then return nil end
    local id = Color.fbGameStartArgv(binaryPath, width, height, argv or {})
    if PZFB.hasSessions() then return id end
    return nil
end

function PZFB.gameSendInput(keycode, pressed)
    if not PZFB.AVAILABLE then return end
    Color.fbGameSendInput(keycode, pressed)
end

function PZFB.gameIsRunning()
    if not PZFB.AVAILABLE then return false end
    return Color.fbGameIsRunning()
end

function PZFB.gameStatus()
    if not PZFB.AVAILABLE then return 0 end
    return Color.fbGameStatus()
end

function PZFB.gameError()
    if not PZFB.AVAILABLE then return "" end
    return Color.fbGameError()
end

--- Stop the game process (graceful: stdin EOF, broken pipe, SIGTERM on Unix, force-kill after ~1.5 s;
--- all off the Lua thread — this call returns immediately).
--- id == nil: legacy unconditional stop of the current game session.
--- id given + sessions supported: stops only if id owns the slot (returns true/false).
--- id given + 1.7.x class files: legacy unconditional stop.
--- @param id number|nil session id from gameStart/gameStartArgs
--- @return boolean|nil
function PZFB.gameStop(id)
    if not PZFB.AVAILABLE then return end
    if id ~= nil and PZFB.hasSessions() then
        return Color.fbGameStopSession(id)
    end
    Color.fbGameStop()
end
