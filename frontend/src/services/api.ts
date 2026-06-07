import axios, { AxiosHeaders, type AxiosError, type AxiosResponse } from 'axios'

export const TOKEN_STORAGE_KEY = 'flashticket.token'
export const ROLE_STORAGE_KEY = 'flashticket.role'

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
  baseURL: import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080/api',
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

  if (isApiEnvelope<unknown>(responseData)) {
    return new ApiRequestError(
      responseData.message || 'Request failed',
      responseData.code,
      error.response?.status,
    )
  }

  return new ApiRequestError(error.message || 'Request failed', undefined, error.response?.status)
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
