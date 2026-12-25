export interface Follower {
  userId: string;
  followedAt: string;
}

export interface Suggestion {
  id: string;
  username: string;
  firstName: string | null;
  lastName: string | null;
  roles: ('BUYER' | 'SELLER')[];
  followersCount: number;
}
