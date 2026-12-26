<template>
  <Teleport to="body">
    <Transition
      enter-active-class="transition duration-200 ease-out"
      enter-from-class="opacity-0"
      enter-to-class="opacity-100"
      leave-active-class="transition duration-150 ease-in"
      leave-from-class="opacity-100"
      leave-to-class="opacity-0"
    >
      <div
        v-if="authStore.authModalOpen"
        class="fixed inset-0 z-[100] flex items-center justify-center p-4 bg-black/40 backdrop-blur-xs"
        @click.self="authStore.closeAuthModal()"
      >
        <div
          class="relative w-full max-w-[740px] rounded-[28px] overflow-hidden shadow-2xl grid grid-cols-1 md:grid-cols-12"
          style="background-color: var(--nf-surface);"
        >
          <!-- 关闭按钮 -->
          <button
            type="button"
            class="absolute top-4 right-4 z-10 w-9 h-9 rounded-full flex items-center justify-center cursor-pointer transition-colors hover:bg-[var(--nf-surface-subtle)]"
            style="color: var(--nf-ink-secondary);"
            aria-label="关闭登录弹窗"
            @click="authStore.closeAuthModal()"
          >
            <X class="w-4 h-4" />
          </button>

          <!-- 左侧暖燕麦氛围品牌区 -->
          <div
            class="md:col-span-5 p-8 flex flex-col justify-between"
            style="background-color: var(--nf-brand-soft);"
          >
            <div class="space-y-3">
              <div
                class="w-11 h-11 rounded-2xl flex items-center justify-center shadow-sm"
                style="background-color: var(--nf-brand);"
              >
                <svg
                  class="w-5 h-5 text-white"
                  viewBox="0 0 24 24"
                  fill="none"
                  stroke="currentColor"
                  stroke-width="2.3"
                  stroke-linecap="round"
                >
                  <path d="M5 7h9M5 12h14M5 17h7" />
                  <circle cx="18" cy="7" r="2.2" fill="currentColor" stroke="none" />
                </svg>
              </div>
              <h2 class="text-xl font-bold pt-2" style="color: var(--nf-ink);">欢迎回到 NoteFlow</h2>
              <p class="text-xs leading-relaxed" style="color: var(--nf-ink-secondary);">
                发现生活里的光影灵感、日常记录与深度分享，用柔和克制的画框收藏每一次停留。
              </p>
            </div>

            <!-- 底部极简氛围卡片（纯 CSS 构图，零外链破图风险） -->
            <div
              class="mt-8 rounded-2xl p-4 space-y-2.5"
              style="background-color: rgba(253, 252, 250, 0.78);"
            >
              <div class="flex items-center gap-2">
                <span class="w-2 h-2 rounded-full" style="background-color: var(--nf-like);" />
                <span class="w-2 h-2 rounded-full" style="background-color: var(--nf-collect);" />
                <span class="w-2 h-2 rounded-full" style="background-color: var(--nf-brand);" />
              </div>
              <p class="text-[12px] font-medium leading-snug" style="color: var(--nf-ink);">
                {{ authStore.authModalTip || '登录后可发布图文/视频笔记、收藏灵感、参与二级评论互动。' }}
              </p>
            </div>
          </div>

          <!-- 右侧登录表单区 -->
          <div class="md:col-span-7 p-7 sm:p-9 flex flex-col justify-center space-y-6">
            <!-- 登录方式切换胶囊 -->
            <div
              class="inline-flex items-center gap-1 p-1 rounded-full self-start"
              style="background-color: var(--nf-surface-subtle);"
            >
              <button
                type="button"
                class="px-4 py-1.5 rounded-full text-xs cursor-pointer transition-all"
                :class="loginType === 1 ? 'font-semibold shadow-xs' : ''"
                :style="tabStyle(loginType === 1)"
                @click="loginType = 1"
              >
                验证码登录
              </button>
              <button
                type="button"
                class="px-4 py-1.5 rounded-full text-xs cursor-pointer transition-all"
                :class="loginType === 2 ? 'font-semibold shadow-xs' : ''"
                :style="tabStyle(loginType === 2)"
                @click="loginType = 2"
              >
                密码登录
              </button>
            </div>

            <form class="space-y-3.5" @submit.prevent="handleSubmit">
              <div>
                <input
                  v-model="phone"
                  type="tel"
                  maxlength="11"
                  autocomplete="tel"
                  placeholder="请输入 11 位手机号"
                  class="w-full px-4 py-3 rounded-2xl text-sm outline-none border border-transparent focus:border-[var(--nf-brand)] transition-colors"
                  style="background-color: var(--nf-surface-subtle); color: var(--nf-ink);"
                />
              </div>

              <!-- 验证码模式 -->
              <div v-if="loginType === 1" class="flex gap-2">
                <input
                  v-model="code"
                  type="text"
                  maxlength="6"
                  autocomplete="one-time-code"
                  placeholder="6 位短信验证码"
                  class="flex-1 min-w-0 px-4 py-3 rounded-2xl text-sm outline-none border border-transparent focus:border-[var(--nf-brand)] transition-colors"
                  style="background-color: var(--nf-surface-subtle); color: var(--nf-ink);"
                />
                <button
                  type="button"
                  :disabled="sendingCode || countdown > 0"
                  class="px-4 py-3 rounded-2xl text-xs font-semibold shrink-0 cursor-pointer transition-colors disabled:opacity-50 disabled:cursor-not-allowed"
                  style="background-color: var(--nf-brand-soft); color: var(--nf-brand-text);"
                  @click="handleSendCode"
                >
                  {{ countdown > 0 ? `${countdown}s 后重试` : sendingCode ? '发送中...' : '获取验证码' }}
                </button>
              </div>

              <!-- 密码模式 -->
              <div v-else>
                <input
                  v-model="password"
                  type="password"
                  autocomplete="current-password"
                  placeholder="请输入账号密码"
                  class="w-full px-4 py-3 rounded-2xl text-sm outline-none border border-transparent focus:border-[var(--nf-brand)] transition-colors"
                  style="background-color: var(--nf-surface-subtle); color: var(--nf-ink);"
                />
              </div>

              <p v-if="formError" class="text-xs px-1" style="color: var(--nf-danger);">
                {{ formError }}
              </p>

              <button
                type="submit"
                :disabled="submitting"
                class="w-full py-3 rounded-full text-sm font-semibold nf-btn-brand cursor-pointer mt-2"
              >
                {{ submitting ? '正在登录...' : loginType === 1 ? '登录 / 自动注册' : '立即登录' }}
              </button>
            </form>

            <p class="text-[11px] text-center leading-relaxed" style="color: var(--nf-ink-muted);">
              未注册手机号使用验证码验证通过后，将自动为您创建 NoteFlow 账号
            </p>
          </div>
        </div>
      </div>
    </Transition>
  </Teleport>
</template>

<script setup lang="ts">
import { onBeforeUnmount, ref, watch } from 'vue'
import { X } from 'lucide-vue-next'
import { useAuthStore } from '@/stores/auth'
import { useToastStore } from '@/stores/toast'
import { loginOrRegister, sendVerificationCode } from '@/api/auth'
import type { LoginType } from '@/types/auth'
import { validatePhone } from '@/utils/format'

const authStore = useAuthStore()
const toastStore = useToastStore()

const loginType = ref<LoginType>(1)
const phone = ref('')
const code = ref('')
const password = ref('')
const formError = ref('')
const sendingCode = ref(false)
const submitting = ref(false)
const countdown = ref(0)

let countdownTimer: number | null = null

function clearTimer() {
  if (countdownTimer !== null) {
    window.clearInterval(countdownTimer)
    countdownTimer = null
  }
}

watch(
  () => authStore.authModalOpen,
  (visible) => {
    if (visible) {
      formError.value = ''
    }
  },
)

onBeforeUnmount(() => {
  clearTimer()
})

function tabStyle(active: boolean) {
  return active
    ? { backgroundColor: 'var(--nf-surface)', color: 'var(--nf-ink)' }
    : { backgroundColor: 'transparent', color: 'var(--nf-ink-secondary)' }
}

async function handleSendCode() {
  formError.value = ''
  if (!validatePhone(phone.value)) {
    formError.value = '请输入正确的 11 位中国大陆手机号'
    return
  }

  sendingCode.value = true
  try {
    await sendVerificationCode({ phone: phone.value.trim() })
    toastStore.show('验证码已发送，请查收', 'success')
    countdown.value = 60
    clearTimer()
    countdownTimer = window.setInterval(() => {
      countdown.value -= 1
      if (countdown.value <= 0) {
        clearTimer()
      }
    }, 1000)
  } catch (err) {
    formError.value = err instanceof Error ? err.message : '验证码发送失败'
  } finally {
    sendingCode.value = false
  }
}

async function handleSubmit() {
  formError.value = ''
  if (!validatePhone(phone.value)) {
    formError.value = '请输入正确的 11 位手机号'
    return
  }
  if (loginType.value === 1 && !code.value.trim()) {
    formError.value = '请输入短信验证码'
    return
  }
  if (loginType.value === 2 && !password.value.trim()) {
    formError.value = '请输入账号密码'
    return
  }

  submitting.value = true
  try {
    const token = await loginOrRegister({
      phone: phone.value.trim(),
      type: loginType.value,
      code: loginType.value === 1 ? code.value.trim() : undefined,
      password: loginType.value === 2 ? password.value : undefined,
    })

    if (!token) {
      formError.value = '未获取到登录凭证，请重试'
      return
    }

    await authStore.completeLogin(token)
    toastStore.show('欢迎回来，已成功登录 NoteFlow', 'success')
    code.value = ''
    password.value = ''
  } catch (err) {
    formError.value = err instanceof Error ? err.message : '登录失败，请检查账号信息'
  } finally {
    submitting.value = false
  }
}
</script>
