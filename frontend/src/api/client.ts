const API_BASE = (import.meta.env.VITE_API_URL ?? '/api/v1').replace(/\/$/, '')
const ACCESS_TOKEN_KEY = 'smart-campus.access-token'
const REFRESH_TOKEN_KEY = 'smart-campus.refresh-token'

export interface AuthTokens {
  accessToken: string
  refreshToken: string
  tokenType: string
  expiresIn: number
}

export interface ApiErrorPayload {
  code?: string
  message?: string
  details?: unknown
}

export class ApiError extends Error {
  readonly status: number
  readonly code?: string

  constructor(
    message: string,
    status: number,
    code?: string,
  ) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.code = code
  }
}

export function saveTokens(tokens: AuthTokens) {
  sessionStorage.setItem(ACCESS_TOKEN_KEY, tokens.accessToken)
  sessionStorage.setItem(REFRESH_TOKEN_KEY, tokens.refreshToken)
}

export function clearTokens() {
  sessionStorage.removeItem(ACCESS_TOKEN_KEY)
  sessionStorage.removeItem(REFRESH_TOKEN_KEY)
}

export function hasSession() {
  return Boolean(sessionStorage.getItem(ACCESS_TOKEN_KEY) || sessionStorage.getItem(REFRESH_TOKEN_KEY))
}

let refreshInProgress: Promise<string | null> | null = null

async function refreshAccessToken(): Promise<string | null> {
  const refreshToken = sessionStorage.getItem(REFRESH_TOKEN_KEY)
  if (!refreshToken) {
    clearTokens()
    return null
  }

  if (!refreshInProgress) {
    refreshInProgress = fetch(`${API_BASE}/auth/refresh`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ refreshToken }),
    })
      .then(async (response) => {
        if (!response.ok) {
          clearTokens()
          return null
        }
        const tokens = (await response.json()) as AuthTokens
        saveTokens(tokens)
        return tokens.accessToken
      })
      .catch(() => {
        clearTokens()
        return null
      })
      .finally(() => {
        refreshInProgress = null
      })
  }

  return refreshInProgress
}

async function readError(response: Response): Promise<ApiError> {
  let payload: ApiErrorPayload | undefined
  try {
    payload = (await response.json()) as ApiErrorPayload
  } catch {
    // The gateway can return an empty body for errors; use a clear status-based message.
  }

  return new ApiError(
    payload?.message ?? `La requête a échoué (${response.status}).`,
    response.status,
    payload?.code,
  )
}

export interface RequestOptions {
  authenticated?: boolean
  retryOnUnauthorized?: boolean
}

export async function apiRequest<T>(
  path: string,
  init: RequestInit = {},
  options: RequestOptions = {},
): Promise<T> {
  const authenticated = options.authenticated ?? true
  const retryOnUnauthorized = options.retryOnUnauthorized ?? true
  const headers = new Headers(init.headers)
  if (init.body && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json')
  }

  const accessToken = sessionStorage.getItem(ACCESS_TOKEN_KEY)
  if (authenticated && accessToken) {
    headers.set('Authorization', `Bearer ${accessToken}`)
  }

  const response = await fetch(`${API_BASE}${path}`, { ...init, headers })
  if (
    response.status === 401 &&
    authenticated &&
    retryOnUnauthorized &&
    !path.startsWith('/auth/')
  ) {
    const refreshedToken = await refreshAccessToken()
    if (refreshedToken) {
      headers.set('Authorization', `Bearer ${refreshedToken}`)
      const retriedResponse = await fetch(`${API_BASE}${path}`, { ...init, headers })
      if (!retriedResponse.ok) {
        throw await readError(retriedResponse)
      }
      if (retriedResponse.status === 204) {
        return undefined as T
      }
      return (await retriedResponse.json()) as T
    }
  }

  if (!response.ok) {
    throw await readError(response)
  }
  if (response.status === 204) {
    return undefined as T
  }
  return (await response.json()) as T
}
