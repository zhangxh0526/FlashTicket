<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { CreditCard, LoaderCircle, ReceiptText, RefreshCw } from 'lucide-vue-next'

import { api, apiData, getErrorMessage } from '../services/api'

interface Order {
  orderNo: string
  tripId: number
  status: string
  amountCents: number
  expiresAt: string
}

const orders = ref<Order[]>([])
const loading = ref(false)
const error = ref('')
const payingOrderNo = ref<string | null>(null)
const paymentNotice = ref('')

const hasOrders = computed(() => orders.value.length > 0)

onMounted(() => {
  loadOrders()
})

async function loadOrders(): Promise<void> {
  loading.value = true
  error.value = ''

  try {
    orders.value = await apiData<Order[]>(api.get('/orders'))
  } catch (caughtError) {
    error.value = getErrorMessage(caughtError)
  } finally {
    loading.value = false
  }
}

async function payOrder(orderNo: string): Promise<void> {
  payingOrderNo.value = orderNo
  error.value = ''
  paymentNotice.value = ''

  try {
    const paidOrder = await apiData<Order>(api.post(`/orders/${encodeURIComponent(orderNo)}/pay`))
    orders.value = orders.value.map((order) => (order.orderNo === orderNo ? paidOrder : order))
    paymentNotice.value = `${paidOrder.orderNo} is now ${paidOrder.status}.`
  } catch (caughtError) {
    error.value = getErrorMessage(caughtError)
  } finally {
    payingOrderNo.value = null
  }
}

function canPay(order: Order): boolean {
  return order.status === 'PENDING_PAYMENT' && payingOrderNo.value === null
}

function statusClass(status: string): string {
  if (status === 'PAID') {
    return 'status-ok'
  }

  if (status === 'PENDING_PAYMENT') {
    return 'status-warn'
  }

  return 'status-muted'
}

function formatAmount(amountCents: number): string {
  return new Intl.NumberFormat(undefined, {
    style: 'currency',
    currency: 'CNY',
  }).format(amountCents / 100)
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
  <section class="workspace" aria-labelledby="orders-title">
    <div class="workspace-heading">
      <div>
        <p class="eyebrow">Payments</p>
        <h2 id="orders-title">Customer orders</h2>
      </div>
      <button class="secondary-button" type="button" :disabled="loading" @click="loadOrders">
        <LoaderCircle v-if="loading" class="spin" :size="16" aria-hidden="true" />
        <RefreshCw v-else :size="16" aria-hidden="true" />
        Refresh
      </button>
    </div>

    <p v-if="error" class="alert error-alert" role="alert">{{ error }}</p>
    <p v-if="paymentNotice" class="alert success-alert" role="status">{{ paymentNotice }}</p>

    <div class="data-table-wrapper">
      <table class="data-table">
        <thead>
          <tr>
            <th>Order</th>
            <th>Trip ID</th>
            <th>Status</th>
            <th>Amount</th>
            <th>Expires</th>
            <th class="action-column">Action</th>
          </tr>
        </thead>
        <tbody>
          <tr v-if="loading && !hasOrders">
            <td colspan="6" class="empty-cell">
              <LoaderCircle class="spin" :size="16" aria-hidden="true" />
              Loading orders...
            </td>
          </tr>
          <tr v-else-if="!hasOrders">
            <td colspan="6" class="empty-cell">
              <ReceiptText :size="16" aria-hidden="true" />
              No orders found.
            </td>
          </tr>
          <tr v-for="order in orders" v-else :key="order.orderNo">
            <td class="strong-cell mono-cell">{{ order.orderNo }}</td>
            <td>{{ order.tripId }}</td>
            <td>
              <span class="status-pill" :class="statusClass(order.status)">
                {{ order.status }}
              </span>
            </td>
            <td>{{ formatAmount(order.amountCents) }}</td>
            <td>{{ formatDateTime(order.expiresAt) }}</td>
            <td class="action-column">
              <button class="primary-button compact-button" type="button" :disabled="!canPay(order)" @click="payOrder(order.orderNo)">
                <LoaderCircle v-if="payingOrderNo === order.orderNo" class="spin" :size="15" aria-hidden="true" />
                <CreditCard v-else :size="15" aria-hidden="true" />
                Pay
              </button>
            </td>
          </tr>
        </tbody>
      </table>
    </div>
  </section>
</template>
