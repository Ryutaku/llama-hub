<script setup>
import { ref } from 'vue'
import DailyUsageView from './DailyUsageView.vue'
import MemberUsageView from './MemberUsageView.vue'
import PageHeader from './PageHeader.vue'

const SUB_TABS = [
  { key: 'member', label: '成员用量', icon: 'fa-solid fa-users' },
  { key: 'daily', label: '每日用量', icon: 'fa-solid fa-chart-line' }
]

const sub = ref('member')
</script>

<template>
  <div>
    <PageHeader
      title="用量统计"
      description="按成员（API Key）或按日聚合分析 Token 消耗与调用表现"
    >
      <template #actions>
        <div class="ui-seg" role="group" aria-label="统计维度">
          <button
            v-for="t in SUB_TABS"
            :key="t.key"
            type="button"
            class="ui-seg-item"
            :class="{ 'ui-seg-active': sub === t.key }"
            @click="sub = t.key"
          >
            <i :class="t.icon" aria-hidden="true"></i>
            {{ t.label }}
          </button>
        </div>
      </template>
    </PageHeader>

    <div class="mt-4">
      <MemberUsageView v-if="sub === 'member'" />
      <DailyUsageView v-else />
    </div>
  </div>
</template>
