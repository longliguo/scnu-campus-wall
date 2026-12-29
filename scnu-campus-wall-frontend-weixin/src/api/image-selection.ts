type ImageSelection = { size: number; type: string }

export function validateSelection(files: ImageSelection[], count: number) {
  if (files.length > count) throw new Error(`最多选择 ${count} 张图片`)
  for (const file of files) {
    if (file.size <= 0) throw new Error('不能选择空图片')
    if (file.size > 5 * 1024 * 1024) throw new Error('请选择小于或等于 5 MB 的图片')
    if (!['png', 'jpeg', 'jpg', 'gif'].includes(file.type.toLowerCase())) {
      throw new Error('请选择 PNG、JPEG 或 GIF 图片')
    }
  }
}

/** 选择后检查再交给页面；后端仍独立核验文件。 */
export function chooseImages(options: UniApp.ChooseImageOptions, onChecking?: (active: boolean) => void) {
  const success = options.success
  uni.chooseImage({ ...options, async success(result) {
    onChecking?.(true)
    try {
      const paths = typeof result.tempFilePaths === 'string' ? [result.tempFilePaths] : result.tempFilePaths
      const files = result.tempFiles as (UniApp.ChooseImageSuccessCallbackResultFile & { type?: string })[]
      const inspected = await Promise.all(paths.map(async (path, index) => {
        const info = await new Promise<UniApp.GetImageInfoSuccessData>((resolve, reject) => {
          uni.getImageInfo({ src: path, success: resolve, fail: reject })
        })
        const size = files[index]?.size
        if (typeof size !== 'number') throw new Error('无法读取图片大小，请重新选择')
        // H5 的 getImageInfo 不返回 type，所选 File 提供 MIME 类型。
        return { size, type: info.type || (files[index]?.type || '').replace(/^image\//i, '') }
      }))
      validateSelection(inspected, options.count || 9)
      success?.(result)
    } catch (error) {
      uni.showToast({ title: error instanceof Error ? error.message : '无法识别图片，请重新选择', icon: 'none' })
    } finally {
      onChecking?.(false)
    }
  } })
}
