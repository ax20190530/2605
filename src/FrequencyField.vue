<template>
  <span class="frequency-field">
    <input type="number" min="0" step="any" :aria-label="label" :disabled="disabled" :value="convert(modelValue,'MHz',unit)" @input="emit('update:modelValue',convert($event.target.value,unit,'MHz'))">
    <select v-model="unit" :aria-label="label+'单位'" :disabled="disabled"><option v-for="(_,key) in factors" :key="key">{{key}}</option></select>
  </span>
</template>
<script setup>
import {ref} from 'vue'
import {convert,factors} from './frequency'
defineProps(['modelValue','label','disabled'])
const emit=defineEmits(['update:modelValue'])
const unit=ref('kHz')
</script>
