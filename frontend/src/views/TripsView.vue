<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { LoaderCircle, RefreshCw, TicketCheck } from 'lucide-vue-next'

import { ApiRequestError, api, apiData, getErrorMessage } from '../services/api'

interface Trip {
  id: number
  tripNo: string
  fromStation: string
  toStation: string
  departAt: string
  arriveAt: string
  availableQuantity: number
  saleStatus: string
}

interface ReserveResult {
  reservationId: number
  orderNo: string
  status: string
}

const trips = ref<Trip[]>([])
const loading = ref(false)
const error = ref('')
const reservingTripId = ref<number | null>(null)
const reservation = ref<ReserveResult | null>(null)
const pendingIdempotencyKeys = ref<Record<string, string>>({})

const hasTrips = computed(() => trips.value.length > 0)

onMounted(() => {
  loadTrips()
})

async function loadTrips(): Promise<void> {
  loading.value = true
  error.value = ''

  try {
    trips.value = await apiData<Trip[]>(api.get('/trips'))
  } catch (caughtError) {
    error.value = getErrorMessage(caughtError)
  } finally {
    loading.value = false
  }
}

async function reserveTrip(trip: Trip): Promise<void> {
  reservingTripId.value = trip.id
  error.value = ''
  reservation.value = null

  try {
    const idempotencyKey = getPendingIdempotencyKey(trip.id)

    reservation.value = await apiData<ReserveResult>(
      api.post('/reservations', {
        tripId: trip.id,
        idempotencyKey,
      }),
    )
    clearPendingIdempotencyKey(trip.id)
    await loadTrips()
  } catch (caughtError) {
    if (shouldClearIdempotencyKey(caughtError)) {
      clearPendingIdempotencyKey(trip.id)
    }
    error.value = getErrorMessage(caughtError)
  } finally {
    reservingTripId.value = null
  }
}

function canReserve(trip: Trip): boolean {
  return trip.saleStatus === 'ON_SALE' && trip.availableQuantity > 0 && reservingTripId.value === null
}

function statusClass(status: string): string {
  return status === 'ON_SALE' ? 'status-ok' : 'status-muted'
}

function buildIdempotencyKey(tripId: number): string {
  if ('randomUUID' in crypto) {
    return `trip-${tripId}-${crypto.randomUUID()}`
  }

  return `trip-${tripId}-${Date.now()}-${Math.random().toString(16).slice(2)}`
}

function getPendingIdempotencyKey(tripId: number): string {
  const mapKey = String(tripId)
  const existingKey = pendingIdempotencyKeys.value[mapKey]

  if (existingKey) {
    return existingKey
  }

  const nextKey = buildIdempotencyKey(tripId)
  pendingIdempotencyKeys.value = {
    ...pendingIdempotencyKeys.value,
    [mapKey]: nextKey,
  }

  return nextKey
}

function clearPendingIdempotencyKey(tripId: number): void {
  const mapKey = String(tripId)
  const nextKeys = { ...pendingIdempotencyKeys.value }
  delete nextKeys[mapKey]
  pendingIdempotencyKeys.value = nextKeys
}

function shouldClearIdempotencyKey(errorValue: unknown): boolean {
  if (!(errorValue instanceof ApiRequestError)) {
    return false
  }

  return (
    errorValue.code === 'OUT_OF_STOCK' ||
    errorValue.code === 'BAD_REQUEST' ||
    errorValue.status === 400 ||
    errorValue.status === 409
  )
}

function formatDateTime(value: string): string {
  return new Intl.DateTimeFormat(undefined, {
    month: 'short',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
  }).format(new Date(value))
}
</script>

<template>
  <section class="workspace" aria-labelledby="trips-title">
    <div class="workspace-heading">
      <div>
        <p class="eyebrow">Inventory</p>
        <h2 id="trips-title">Trips open for reservation</h2>
      </div>
      <button class="secondary-button" type="button" :disabled="loading" @click="loadTrips">
        <LoaderCircle v-if="loading" class="spin" :size="16" aria-hidden="true" />
        <RefreshCw v-else :size="16" aria-hidden="true" />
        Refresh
      </button>
    </div>

    <p v-if="error" class="alert error-alert" role="alert">{{ error }}</p>
    <div v-if="reservation" class="alert success-alert" role="status">
      <span>
        Reserved order <strong>{{ reservation.orderNo }}</strong> with status
        <strong>{{ reservation.status }}</strong>.
      </span>
      <RouterLink class="inline-link" to="/orders">View orders</RouterLink>
    </div>

    <div class="data-table-wrapper">
      <table class="data-table">
        <thead>
          <tr>
            <th>Trip</th>
            <th>Route</th>
            <th>Depart</th>
            <th>Arrive</th>
            <th>Available</th>
            <th>Status</th>
            <th class="action-column">Action</th>
          </tr>
        </thead>
        <tbody>
          <tr v-if="loading && !hasTrips">
            <td colspan="7" class="empty-cell">
              <LoaderCircle class="spin" :size="16" aria-hidden="true" />
              Loading trips...
            </td>
          </tr>
          <tr v-else-if="!hasTrips">
            <td colspan="7" class="empty-cell">No trips are currently available.</td>
          </tr>
          <tr v-for="trip in trips" v-else :key="trip.id">
            <td class="strong-cell">{{ trip.tripNo }}</td>
            <td>
              <span class="route-line">
                {{ trip.fromStation }}
                <span aria-hidden="true">&rarr;</span>
                {{ trip.toStation }}
              </span>
            </td>
            <td>{{ formatDateTime(trip.departAt) }}</td>
            <td>{{ formatDateTime(trip.arriveAt) }}</td>
            <td>{{ trip.availableQuantity }}</td>
            <td>
              <span class="status-pill" :class="statusClass(trip.saleStatus)">
                {{ trip.saleStatus }}
              </span>
            </td>
            <td class="action-column">
              <button class="primary-button compact-button" type="button" :disabled="!canReserve(trip)" @click="reserveTrip(trip)">
                <LoaderCircle v-if="reservingTripId === trip.id" class="spin" :size="15" aria-hidden="true" />
                <TicketCheck v-else :size="15" aria-hidden="true" />
                Reserve
              </button>
            </td>
          </tr>
        </tbody>
      </table>
    </div>
  </section>
</template>
