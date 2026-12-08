import { defineStore } from 'pinia'

export const useAdminStore = defineStore('admin', {
  state: () => ({
    permissions: [],
    role: '',           // SUPER_ADMIN / EDITOR / CONTENT_MODERATOR / COACH
    nickname: '',
    pendingCount: 0,
    pendingDetail: {},
    overview: null      // 工作台聚合数据，供菜单徽标复用
  }),
  getters: {
    hasAll: (state) => state.permissions.includes('all'),
    isCoach: (state) => state.role === 'COACH',
    isSuperAdmin: (state) => state.role === 'SUPER_ADMIN',
    can(state) {
      return (code) => !code || state.permissions.includes('all') || state.permissions.includes(code)
    }
  },
  actions: {
    setPermissions(perms) { this.permissions = perms || [] },
    setRole(role) { this.role = role || '' },
    setNickname(name) { this.nickname = name || '' },
    setPendingCount(n) { this.pendingCount = n },
    setPendingDetail(d) { this.pendingDetail = d || {} },
    setOverview(data) { this.overview = data || null },
    reset() {
      this.permissions = []
      this.role = ''
      this.nickname = ''
      this.pendingCount = 0
      this.pendingDetail = {}
      this.overview = null
    }
  }
})
