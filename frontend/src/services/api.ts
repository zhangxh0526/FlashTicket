import axios, { AxiosHeaders, type AxiosError, type AxiosResponse } from 'axios'

export const TOKEN_STORAGE_KEY = 'flashticket.token'
export const ROLE_STORAGE_KEY = 'flashticket.role'
export const AUTH_EXPIRED_EVENT = 'flashticket:auth-expired'

export interface AuthExpiredDetail {
  message: string
  status?: number
}

export interface ApiEnvelope<T> {
  success: boolean
  code: string
  message: string
  data: T
}

export class ApiRequestError extends Error {
  code?: string
  status?: number

  constructor(message: string, code?: string, status?: number) {
    super(message)
    this.name = 'ApiRequestError'
    this.code = code
    this.status = status
  }
}

export const api = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL ?? '/api',
})

api.interceptors.request.use((config) => {
  const token = localStorage.getItem(TOKEN_STORAGE_KEY)

  if (token) {
    const headers = AxiosHeaders.from(config.headers)
    headers.set('Authorization', `Bearer ${token}`)
    config.headers = headers
  }

  return config
})

api.interceptors.response.use(
  (response: AxiosResponse) => {
    response.data = unwrapApiResponse(response.data)
    return response
  },
  (error: AxiosError) => Promise.reject(normalizeApiError(error)),
)

export async function apiData<T>(request: Promise<AxiosResponse<T>>): Promise<T> {
  const response = await request
  return response.data
}

export function unwrapApiResponse<T>(payload: ApiEnvelope<T> | T): T {
  if (!isApiEnvelope<T>(payload)) {
    return payload
  }

  if (!payload.success) {
    throw new ApiRequestError(payload.message || 'Request failed', payload.code)
  }

  return payload.data
}

export function getErrorMessage(error: unknown): string {
  if (error instanceof ApiRequestError) {
    return error.message
  }

  if (error instanceof Error) {
    return error.message
  }

  return 'Request failed'
}

function normalizeApiError(error: AxiosError): ApiRequestError {
  const responseData = error.response?.data
  const status = error.response?.status
  const authFailure = isSessionFailure(status, error.config?.url)
  const fallbackMessage = authFailure
    ? sessionFailureMessage(status)
    : error.message || 'Request failed'
  const apiError = isApiEnvelope<unknown>(responseData)
    ? new ApiRequestError(responseData.message || fallbackMessage, responseData.code, status)
    : new ApiRequestError(fallbackMessage, undefined, status)

  if (authFailure) {
    clearStoredSession()
    emitAuthExpired(apiError.message, status)
  }

  return apiError
}

function isSessionFailure(status: number | undefined, url: string | undefined): boolean {
  return (status === 401 || status === 403) && !isAuthEndpoint(url)
}

function isAuthEndpoint(url: string | undefined): boolean {
  return typeof url === 'string' && /(^|\/)auth\//.test(url)
}

function sessionFailureMessage(status: number | undefined): string {
  if (status === 403) {
    return 'Access denied. Sign in with an authorized account.'
  }

  return 'Session expired. Sign in again.'
}

function clearStoredSession(): void {
  localStorage.removeItem(TOKEN_STORAGE_KEY)
  localStorage.removeItem(ROLE_STORAGE_KEY)
}

function emitAuthExpired(message: string, status: number | undefined): void {
  window.dispatchEvent(
    new CustomEvent<AuthExpiredDetail>(AUTH_EXPIRED_EVENT, {
      detail: { message, status },
    }),
  )
}

function isApiEnvelope<T>(value: unknown): value is ApiEnvelope<T> {
  if (!isRecord(value)) {
    return false
  }

  return (
    typeof value.success === 'boolean' &&
    typeof value.code === 'string' &&
    typeof value.message === 'string' &&
    'data' in value
  )
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null
}
