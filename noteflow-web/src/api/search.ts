import { requestPage, type RequestOptions } from '@/utils/request'
import type { SearchNoteItem, SearchNoteReq, SearchUserItem, SearchUserReq } from '@/types/search'
import { toEntityId } from '@/utils/format'

export async function searchNotes(data: SearchNoteReq, options?: Partial<RequestOptions>) {
  const res = await requestPage<SearchNoteItem>({
    url: '/search/search/note',
    method: 'POST',
    data: {
      keyword: data.keyword?.trim() || '',
      pageNo: data.pageNo,
      type: data.type ?? null,
      sort: data.sort ?? null,
      publishTimeRange: data.publishTimeRange ?? null,
    },
    ...options,
  })
  res.data = (res.data || []).map((item) => ({
    ...item,
    noteId: toEntityId(item.noteId),
  }))
  return res
}

export async function searchUsers(data: SearchUserReq, options?: Partial<RequestOptions>) {
  const res = await requestPage<SearchUserItem>({
    url: '/search/search/user',
    method: 'POST',
    data: {
      keyword: data.keyword.trim(),
      pageNo: data.pageNo,
    },
    ...options,
  })
  res.data = (res.data || []).map((item) => ({
    ...item,
    userId: toEntityId(item.userId),
  }))
  return res
}
