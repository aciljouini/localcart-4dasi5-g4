export type Visibility = 'PUBLIC' | 'FOLLOWERS';

export interface Post {
  id: number;
  authorId: string;
  content: string;
  imageUrl: string | null;
  visibility: Visibility;
  originalPostId: number | null;
  likesCount: number;
  sharesCount: number;
  createdAt: string;
  likedByMe: boolean;
}

export interface FeedPage {
  items: Post[];
  nextCursor: number | null;
}

export interface CreatePostRequest {
  content: string;
  imageUrl: string | null;
  visibility: Visibility;
}

export interface SharePostRequest {
  comment: string | null;
  visibility: Visibility;
}

export interface LikeResult {
  postId: number;
  likesCount: number;
}
