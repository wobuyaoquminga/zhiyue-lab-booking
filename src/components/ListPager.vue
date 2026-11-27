<script setup>
defineProps({ current: Number, total: Number, size: Number })
defineEmits(['update:current'])
</script>

<template>
  <div class="list-pager">
    <span class="muted">共 {{ total }} 条</span>
    <a-pagination
      :current="current"
      :total="total"
      :page-size="size"
      :show-size-changer="false"
      @update:current="$emit('update:current', $event)"
    />
  </div>
</template>
