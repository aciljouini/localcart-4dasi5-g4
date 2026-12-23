import { Component, inject, output } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Field } from '../../../shared/ui/field';
import { Action } from '../../../shared/util/async-state';
import { httpUrl, notBlank } from '../../../shared/util/validators';
import { Post, Visibility } from '../models/post.model';
import { PostService } from '../services/post.service';

@Component({
  selector: 'app-post-composer',
  imports: [ReactiveFormsModule, Field],
  template: `
    <form class="card card-body space-y-4" [formGroup]="form" (ngSubmit)="submit()">
      <app-field label="Quoi de neuf ?" [control]="form.controls.content">
        <textarea class="input" rows="3" formControlName="content" placeholder="Partagez une nouveauté, une création, un conseil…"></textarea>
      </app-field>
      <div class="grid gap-4 sm:grid-cols-2">
        <app-field label="Image (facultatif)" [control]="form.controls.imageUrl">
          <input class="input" type="url" formControlName="imageUrl" placeholder="https://…" />
        </app-field>
        <app-field label="Visibilité" [control]="form.controls.visibility">
          <select class="input" formControlName="visibility">
            <option value="PUBLIC">Public</option>
            <option value="FOLLOWERS">Mes abonnés</option>
          </select>
        </app-field>
      </div>
      <div class="flex justify-end">
        <button type="submit" class="btn btn-primary" [disabled]="action.busy()">Publier</button>
      </div>
    </form>
  `,
})
export class PostComposer {
  private readonly posts = inject(PostService);
  protected readonly action = new Action();
  readonly created = output<Post>();

  protected readonly form = inject(NonNullableFormBuilder).group({
    content: ['', [notBlank, Validators.maxLength(5000)]],
    imageUrl: ['', httpUrl],
    visibility: ['PUBLIC' as Visibility],
  });

  protected submit(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid) {
      return;
    }
    const { content, imageUrl, visibility } = this.form.getRawValue();
    this.action.run(
      this.posts.create({ content: content.trim(), imageUrl: imageUrl.trim() || null, visibility }),
      {
        success: 'Publication mise en ligne.',
        done: (post) => {
          this.form.reset();
          this.created.emit(post);
        },
      },
    );
  }
}
