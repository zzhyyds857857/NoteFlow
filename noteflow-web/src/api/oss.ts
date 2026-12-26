import { requestData } from '@/utils/request'

/**
 * 上传图片或视频到对象存储（noteflow-oss），返回可访问文件 URL
 */
export function uploadFile(file: File) {
  const formData = new FormData()
  formData.append('file', file)

  return requestData<string>({
    url: '/oss/file/upload',
    method: 'POST',
    data: formData,
    headers: {
      'Content-Type': 'multipart/form-data',
    },
    timeout: 60000,
  })
}
