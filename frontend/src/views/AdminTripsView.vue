<script setup lang="ts">
import { reactive, ref } from 'vue'
import { CheckCircle2, LoaderCircle, PlusCircle } from 'lucide-vue-next'

import { api, apiData, getErrorMessage } from '../services/api'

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

const form = reactive({
  tripNo: '',
  fromStationCode: '',
  toStationCode: '',
  departAt: '',
  arriveAt: '',
  totalQuantity: 100,
})

const submitting = ref(false)
const error = ref('')
const createdTrip = ref<Trip | null>(null)

async function submit(): Promise<void> {
  error.value = ''
  createdTrip.value = null

  const validationError = validateForm()
  if (validationError) {
    error.value = validationError
    return
  }

  submitting.value = true

  try {
    createdTrip.value = await apiData<Trip>(
      api.post('/admin/trips', {
        tripNo: form.tripNo.trim(),
        fromStationCode: form.fromStationCode.trim().toUpperCase(),
        toStationCode: form.toStationCode.trim().toUpperCase(),
        departAt: toInstant(form.departAt),
        arriveAt: toInstant(form.arriveAt),
        totalQuantity: form.totalQuantity,
      }),
    )
  } catch (caughtError) {
    error.value = getErrorMessage(caughtError)
  } finally {
    submitting.value = false
  }
}

function validateForm(): string {
  if (!form.tripNo.trim()) {
    return 'Trip number is required.'
  }

  if (!form.fromStationCode.trim() || !form.toStationCode.trim()) {
    return 'Both station codes are required.'
  }

  if (!form.departAt || !form.arriveAt) {
    return 'Departure and arrival times are required.'
  }

  if (new Date(form.arriveAt).getTime() <= new Date(form.departAt).getTime()) {
    return 'Arrival time must be after departure time.'
  }

  if (!Number.isInteger(form.totalQuantity) || form.totalQuantity < 1) {
    return 'Total quantity must be at least 1.'
  }

  return ''
}

function toInstant(localDateTime: string): string {
  return new Date(localDateTime).toISOString()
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
  <section class="workspace" aria-labelledby="admin-trips-title">
    <div class="workspace-heading">
      <div>
        <p class="eyebrow">Admin</p>
        <h2 id="admin-trips-title">Create a trip</h2>
      </div>
    </div>

    <form class="form-grid" @submit.prevent="submit">
      <label class="field">
        <span>Trip number</span>
        <input v-model="form.tripNo" name="tripNo" maxlength="32" placeholder="G2048" required />
      </label>

      <label class="field">
        <span>From station code</span>
        <input v-model="form.fromStationCode" name="fromStationCode" maxlength="16" placeholder="SHA" required />
      </label>

      <label class="field">
        <span>To station code</span>
        <input v-model="form.toStationCode" name="toStationCode" maxlength="16" placeholder="NJB" required />
      </label>

      <label class="field">
        <span>Depart at</span>
        <input v-model="form.departAt" name="departAt" type="datetime-local" required />
      </label>

      <label class="field">
        <span>Arrive at</span>
        <input v-model="form.arriveAt" name="arriveAt" type="datetime-local" required />
      </label>

      <label class="field">
        <span>Total quantity</span>
        <input v-model.number="form.totalQuantity" name="totalQuantity" type="number" min="1" step="1" required />
      </label>

      <p class="field-hint form-span">Known seed station codes include SHA, NJB, and HZD.</p>
      <p v-if="error" class="alert error-alert form-span" role="alert">{{ error }}</p>
      <div v-if="createdTrip" class="alert success-alert form-span" role="status">
        <CheckCircle2 :size="16" aria-hidden="true" />
        <span>
          Created {{ createdTrip.tripNo }} from {{ createdTrip.fromStation }} to
          {{ createdTrip.toStation }}, departing {{ formatDateTime(createdTrip.departAt) }}.
        </span>
      </div>

      <div class="form-actions form-span">
        <button class="primary-button" type="submit" :disabled="submitting">
          <LoaderCircle v-if="submitting" class="spin" :size="16" aria-hidden="true" />
          <PlusCircle v-else :size="16" aria-hidden="true" />
          {{ submitting ? 'Creating...' : 'Create trip' }}
        </button>
      </div>
    </form>
  </section>
</template>
