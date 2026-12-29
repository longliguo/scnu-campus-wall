export const catAvatars = ['橘子', '薄荷', '海盐', '三花', '星夜', '桃桃', '拿铁', '墨点', '栗子']
  .map((name, index) => ({ name, path: '/static/wall/avatars/0' + (index + 1) + '.png' }))

export const defaultAvatar = catAvatars[0].path

// #ifdef MP-WEIXIN
declare const wx: { env: { USER_DATA_PATH: string } }
// #endif

/** 微信上传需要本地文件。仅将选中的内置头像复制到应用目录，九款各复用一份。 */
export async function avatarUploadPath(path: string): Promise<string> {
  // #ifdef MP-WEIXIN
  const index = catAvatars.findIndex(item => item.path === path)
  if (index >= 0) {
    const files = uni.getFileSystemManager()
    const destPath = wx.env.USER_DATA_PATH + '/campus-cat-v1-' + index + '.png'
    return new Promise((resolve, reject) => {
      files.access({
        path: destPath,
        success: () => resolve(destPath),
        fail: () => files.copyFile({
          srcPath: path, destPath,
          success: () => resolve(destPath),
          fail: () => reject(new Error('无法读取预设头像，请重试')),
        }),
      })
    })
  }
  // #endif
  return path
}
