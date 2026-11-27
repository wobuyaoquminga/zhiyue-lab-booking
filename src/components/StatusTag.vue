<script setup>
defineProps({ status: String })
const colors = {
  开放中: 'green',
  有空闲: 'green',
  已通过: 'green',
  正常: 'green',
  已发布: 'green',
  待审核: 'gold',
  维护中: 'gold',
  已驳回: 'red',
  已完成: 'blue',
}
</script>

<template>
  <a-tag :class="['status-tag', colors[status]]" :bordered="false">{{ status }}</a-tag>
</template>
