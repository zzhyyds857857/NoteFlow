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
        v-if="visible"
        class="fixed inset-0 z-[100] flex items-center justify-center p-4 bg-black/40 backdrop-blur-xs"
        @click.self="emit('close')"
      >
        <div
          class="w-full max-w-lg rounded-[26px] overflow-hidden shadow-2xl"
          style="background-color: var(--nf-surface);"
        >
          <!-- 顶部标题栏 -->
          <div
            class="px-6 py-4 border-b flex items-center justify-between"
            style="border-color: var(--nf-border);"
          >
            <div class="flex items-center gap-1 p-1 rounded-full" style="background-color: var(--nf-surface-subtle);">
              <button
                type="button"
                class="px-4 py-1.5 rounded-full text-xs cursor-pointer transition-all"
                :class="activeTab === 'profile' ? 'font-semibold shadow-xs' : ''"
                :style="tabStyle(activeTab === 'profile')"
                @click="activeTab = 'profile'"
              >
                编辑资料
              </button>
              <button
                type="button"
                class="px-4 py-1.5 rounded-full text-xs cursor-pointer transition-all"
                :class="activeTab === 'password' ? 'font-semibold shadow-xs' : ''"
                :style="tabStyle(activeTab === 'password')"
                @click="activeTab = 'password'"
              >
                修改密码
              </button>
            </div>

            <button
              type="button"
              class="w-8 h-8 rounded-full flex items-center justify-center cursor-pointer hover:bg-[var(--nf-surface-subtle)]"
              style="color: var(--nf-ink-secondary);"
              @click="emit('close')"
            >
              <X class="w-4 h-4" />
            </button>
          </div>

          <!-- 基本资料表单 -->
          <form
            v-if="activeTab === 'profile'"
            class="p-6 space-y-4 max-h-[75vh] overflow-y-auto"
            @submit.prevent="handleSaveProfile"
          >
            <!-- 头像与背景图上传 -->
            <div class="flex items-center justify-between gap-4 p-4 rounded-2xl" style="background-color: var(--nf-surface-subtle);">
              <div class="flex items-center gap-3.5">
                <UserAvatar :src="avatarPreview || profile?.avatar" :name="nickname || profile?.nickname" :size="56" />
                <div>
                  <div class="text-xs font-semibold">个人头像</div>
                  <div class="text-[11px] mt-0.5" style="color: var(--nf-ink-muted);">支持 JPG / PNG / WebP</div>
                </div>
              </div>
              <div class="flex items-center gap-2">
                <label class="px-3.5 py-1.5 rounded-full text-xs font-medium cursor-pointer" style="background-color: var(--nf-surface); color: var(--nf-ink);">
                  更换头像
                  <input type="file" accept="image/*" class="hidden" @change="onAvatarPick" />
                </label>
                <label class="px-3 py-1.5 rounded-full text-xs cursor-pointer" style="background-color: var(--nf-surface); color: var(--nf-ink-secondary);">
                  {{ bgFile ? '已选背景图' : '背景图' }}
                  <input type="file" accept="image/*" class="hidden" @change="onBgPick" />
                </label>
              </div>
            </div>

            <div class="grid grid-cols-1 sm:grid-cols-2 gap-3.5">
              <div>
                <label class="block text-xs font-medium mb-1.5" style="color: var(--nf-ink-secondary);">昵称（2–24 字符）</label>
                <input
                  v-model="nickname"
                  type="text"
                  maxlength="24"
                  placeholder="请输入昵称"
                  class="w-full px-3.5 py-2.5 rounded-2xl text-sm outline-none border border-transparent focus:border-[var(--nf-brand)]"
                  style="background-color: var(--nf-surface-subtle); color: var(--nf-ink);"
                />
              </div>
              <div>
                <label class="block text-xs font-medium mb-1.5" style="color: var(--nf-ink-secondary);">NoteFlow 号（6–15 位）</label>
                <input
                  v-model="noteflowId"
                  type="text"
                  maxlength="15"
                  placeholder="字母 / 数字 / 下划线"
                  class="w-full px-3.5 py-2.5 rounded-2xl text-sm outline-none border border-transparent focus:border-[var(--nf-brand)]"
                  style="background-color: var(--nf-surface-subtle); color: var(--nf-ink);"
                />
              </div>
            </div>

            <div class="grid grid-cols-1 sm:grid-cols-2 gap-3.5">
              <div>
                <label class="block text-xs font-medium mb-1.5" style="color: var(--nf-ink-secondary);">性别</label>
                <div class="flex items-center gap-2">
                  <button
                    type="button"
                    class="flex-1 py-2 rounded-2xl text-xs font-medium cursor-pointer transition-colors"
                    :style="sexStyle(sex === 1)"
                    @click="sex = 1"
                  >
                    男
                  </button>
                  <button
                    type="button"
                    class="flex-1 py-2 rounded-2xl text-xs font-medium cursor-pointer transition-colors"
                    :style="sexStyle(sex === 0)"
                    @click="sex = 0"
                  >
                    女
                  </button>
                </div>
              </div>
              <div>
                <label class="block text-xs font-medium mb-1.5" style="color: var(--nf-ink-secondary);">生日（可选）</label>
                <input
                  v-model="birthday"
                  type="date"
                  class="w-full px-3.5 py-2 rounded-2xl text-sm outline-none border border-transparent focus:border-[var(--nf-brand)]"
                  style="background-color: var(--nf-surface-subtle); color: var(--nf-ink);"
                />
              </div>
            </div>

            <div>
              <div class="flex items-center justify-between mb-1.5">
                <label class="text-xs font-medium" style="color: var(--nf-ink-secondary);">个人简介</label>
                <span class="text-[11px] tabular-nums" style="color: var(--nf-ink-muted);">{{ introduction.length }} / 100</span>
              </div>
              <textarea
                v-model="introduction"
                rows="3"
                maxlength="100"
                placeholder="介绍一下你自己..."
                class="w-full px-3.5 py-2.5 rounded-2xl text-sm outline-none resize-none border border-transparent focus:border-[var(--nf-brand)]"
                style="background-color: var(--nf-surface-subtle); color: var(--nf-ink);"
              />
            </div>

            <p v-if="errorMsg" class="text-xs" style="color: var(--nf-danger);">{{ errorMsg }}</p>

            <div class="flex justify-end gap-2.5 pt-2">
              <button
                type="button"
                class="px-5 py-2 rounded-full text-xs font-medium nf-btn-subtle cursor-pointer"
                @click="emit('close')"
              >
                取消
              </button>
              <button
                type="submit"
                :disabled="saving"
                class="px-6 py-2 rounded-full text-xs font-semibold nf-btn-brand cursor-pointer"
              >
                {{ saving ? '保存中...' : '保存修改' }}
              </button>
            </div>
          </form>

          <!-- 修改密码表单 -->
          <form v-else class="p-6 space-y-4" @submit.prevent="handleUpdatePassword">
            <div>
              <label class="block text-xs font-medium mb-1.5" style="color: var(--nf-ink-secondary);">新密码</label>
              <input
                v-model="newPassword"
                type="password"
                autocomplete="new-password"
                placeholder="请输入 6 位以上新密码"
                class="w-full px-4 py-2.5 rounded-2xl text-sm outline-none border border-transparent focus:border-[var(--nf-brand)]"
                style="background-color: var(--nf-surface-subtle); color: var(--nf-ink);"
              />
            </div>
            <div>
              <label class="block text-xs font-medium mb-1.5" style="color: var(--nf-ink-secondary);">确认新密码</label>
              <input
                v-model="confirmPassword"
                type="password"
                autocomplete="new-password"
                placeholder="再次输入新密码"
                class="w-full px-4 py-2.5 rounded-2xl text-sm outline-none border border-transparent focus:border-[var(--nf-brand)]"
                style="background-color: var(--nf-surface-subtle); color: var(--nf-ink);"
              />
            </div>

            <p v-if="pwdError" class="text-xs" style="color: var(--nf-danger);">{{ pwdError }}</p>

            <div class="flex justify-end gap-2.5 pt-2">
              <button
                type="button"
                class="px-5 py-2 rounded-full text-xs font-medium nf-btn-subtle cursor-pointer"
                @click="emit('close')"
              >
                取消
              </button>
              <button
                type="submit"
                :disabled="updatingPwd"
                class="px-6 py-2 rounded-full text-xs font-semibold nf-btn-brand cursor-pointer"
              >
                {{ updatingPwd ? '提交中...' : '确认修改' }}
              </button>
            </div>
          </form>
        </div>
      </div>
    </Transition>
  </Teleport>
</template>

<script setup lang="ts">
import { onBeforeUnmount, ref, watch } from 'vue'
import { X } from 'lucide-vue-next'
import type { EntityId } from '@/types/common'
import type { UserProfile, UserSex } from '@/types/user'
import { updateUserProfile } from '@/api/user'
import { updateAccountPassword } from '@/api/auth'
import { useToastStore } from '@/stores/toast'
import { validateNickname, validateNoteflowId } from '@/utils/format'
import UserAvatar from '@/components/common/UserAvatar.vue'

const props = defineProps<{
  visible: boolean
  userId: EntityId
  profile: UserProfile | null
}>()

const emit = defineEmits<{
  close: []
  saved: []
}>()

const toastStore = useToastStore()
const activeTab = ref<'profile' | 'password'>('profile')

// 基本资料状态
const nickname = ref('')
const noteflowId = ref('')
const sex = ref<UserSex | null>(null)
const birthday = ref('')
const introduction = ref('')
const avatarFile = ref<File | null>(null)
const bgFile = ref<File | null>(null)
const avatarPreview = ref('')
const errorMsg = ref('')
const saving = ref(false)

// 密码状态
const newPassword = ref('')
const confirmPassword = ref('')
const pwdError = ref('')
const updatingPwd = ref(false)

function revokePreview() {
  if (avatarPreview.value) {
    URL.revokeObjectURL(avatarPreview.value)
    avatarPreview.value = ''
  }
}

watch(
  () => props.visible,
  (isOpen) => {
    if (isOpen) {
      activeTab.value = 'profile'
      nickname.value = props.profile?.nickname || ''
      noteflowId.value = props.profile?.noteflowId || ''
      sex.value = props.profile?.sex === 0 || props.profile?.sex === 1 ? props.profile.sex : null
      birthday.value = ''
      introduction.value = props.profile?.introduction || ''
      avatarFile.value = null
      bgFile.value = null
      revokePreview()
      errorMsg.value = ''
      pwdError.value = ''
      newPassword.value = ''
      confirmPassword.value = ''
    } else {
      revokePreview()
    }
  },
)

onBeforeUnmount(revokePreview)

function tabStyle(active: boolean) {
  return active
    ? { backgroundColor: 'var(--nf-surface)', color: 'var(--nf-ink)' }
    : { backgroundColor: 'transparent', color: 'var(--nf-ink-secondary)' }
}

function sexStyle(active: boolean) {
  return active
    ? { backgroundColor: 'var(--nf-brand)', color: '#ffffff' }
    : { backgroundColor: 'var(--nf-surface-subtle)', color: 'var(--nf-ink-secondary)' }
}

function onAvatarPick(event: Event) {
  const file = (event.target as HTMLInputElement).files?.[0]
  if (!file) return
  revokePreview()
  avatarFile.value = file
  avatarPreview.value = URL.createObjectURL(file)
}

function onBgPick(event: Event) {
  const file = (event.target as HTMLInputElement).files?.[0]
  if (!file) return
  bgFile.value = file
}

async function handleSaveProfile() {
  errorMsg.value = ''
  if (!props.userId) {
    errorMsg.value = '未解析到当前用户 ID，请刷新后重试'
    return
  }

  const nextNickname = nickname.value.trim()
  const prevNickname = (props.profile?.nickname || '').trim()
  const nicknameChanged = Boolean(nextNickname) && nextNickname !== prevNickname

  const nextNoteflowId = noteflowId.value.trim()
  const prevNoteflowId = (props.profile?.noteflowId || '').trim()
  const noteflowIdChanged = Boolean(nextNoteflowId) && nextNoteflowId !== prevNoteflowId

  const nextIntro = introduction.value.trim()
  const prevIntro = (props.profile?.introduction || '').trim()
  const introChanged = Boolean(nextIntro) && nextIntro !== prevIntro

  const sexChanged =
    (sex.value === 0 || sex.value === 1) && sex.value !== props.profile?.sex

  // 仅对用户实际修改过的字段做格式校验，兼容历史 5 位 NoteFlow 号账号修改简介/头像等资料
  if (nicknameChanged) {
    const err = validateNickname(nextNickname)
    if (err) {
      errorMsg.value = err
      return
    }
  }

  if (noteflowIdChanged) {
    const err = validateNoteflowId(nextNoteflowId)
    if (err) {
      errorMsg.value = err
      return
    }
  }

  if (introChanged && nextIntro.length > 100) {
    errorMsg.value = '个人简介不能超过 100 字'
    return
  }

  if (
    !avatarFile.value &&
    !bgFile.value &&
    !nicknameChanged &&
    !noteflowIdChanged &&
    !sexChanged &&
    !birthday.value &&
    !introChanged
  ) {
    toastStore.show('未检测到资料变更')
    emit('close')
    return
  }

  saving.value = true
  try {
    await updateUserProfile({
      userId: props.userId,
      avatar: avatarFile.value,
      backgroundImg: bgFile.value,
      nickname: nicknameChanged ? nextNickname : undefined,
      noteflowId: noteflowIdChanged ? nextNoteflowId : undefined,
      sex: sexChanged ? sex.value : null,
      birthday: birthday.value || undefined,
      introduction: introChanged ? nextIntro : undefined,
    })
    toastStore.show('个人资料已更新', 'success')
    emit('saved')
    emit('close')
  } catch (err) {
    errorMsg.value = err instanceof Error ? err.message : '更新资料失败'
  } finally {
    saving.value = false
  }
}

async function handleUpdatePassword() {
  pwdError.value = ''
  if (newPassword.value.length < 6) {
    pwdError.value = '新密码长度至少为 6 位'
    return
  }
  if (newPassword.value !== confirmPassword.value) {
    pwdError.value = '两次输入的密码不一致'
    return
  }

  updatingPwd.value = true
  try {
    await updateAccountPassword({ newPassword: newPassword.value })
    toastStore.show('密码修改成功，下次登录请使用新密码', 'success')
    emit('close')
  } catch (err) {
    pwdError.value = err instanceof Error ? err.message : '修改密码失败'
  } finally {
    updatingPwd.value = false
  }
}
</script>
