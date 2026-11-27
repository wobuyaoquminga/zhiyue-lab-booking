<script setup>
import zhCN from 'ant-design-vue/es/locale/zh_CN'
import dayjs from 'dayjs'
import 'dayjs/locale/zh-cn'

dayjs.locale('zh-cn')

const theme = {
  token: {
    colorPrimary: '#1F4FE0',
    colorText: '#111827',
    colorTextSecondary: '#515D70',
    colorSuccess: '#12704C',
    colorLink: '#1F4FE0',
    colorBorder: '#E2E7EF',
    colorBorderSecondary: '#E2E7EF',
    colorError: '#B52739',
    colorBgLayout: '#F5F7FB',
    colorBgMask: 'rgba(17, 24, 39, 0.38)',
    fontFamily: 'Inter, system-ui, "Microsoft YaHei", sans-serif',
    borderRadius: 8,
    borderRadiusLG: 12,
    controlHeight: 40,
    controlHeightLG: 44,
  },
  components: {
    Table: { headerSplitColor: 'transparent', headerBg: '#F5F7FB', headerColor: '#515D70' },
  },
}
</script>

<template>
  <a-config-provider :theme="theme" :locale="zhCN" :auto-insert-space-in-button="false">
    <router-view />
  </a-config-provider>
</template>
